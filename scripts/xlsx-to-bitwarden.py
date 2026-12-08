import argparse
import json
import re
import sys
import uuid
from pathlib import Path

from openpyxl import load_workbook
from openpyxl.utils import get_column_letter

DEFAULT_SHEET = "Пароли"

LOGIN = "login"
PASSWORD = "password"
SITE = "site"
CONTACT = "contact"
STATUS = "status"
TAG = "tag"
QUESTION = "question"

HEADERS = {
    LOGIN: {"логин", "login", "username"},
    PASSWORD: {"пароль", "password"},
    SITE: {"сайт/программа", "сайт", "программа", "site", "url"},
    CONTACT: {"почта/телефон", "почта", "телефон", "email", "phone"},
    STATUS: {"статус", "status"},
    TAG: {"тэг", "тег", "tag"},
    QUESTION: {"секретный вопрос", "secret question"},
}

NOTE_LABELS = {
    CONTACT: "Почта/телефон",
    QUESTION: "Секретный вопрос",
}

TAG_SEPARATORS = re.compile(r"[,;\n]")

DOMAIN = re.compile(r"^(?:[a-z][a-z0-9+.-]*://)?(?:[\w-]+\.)+[a-z]{2,}(?::\d+)?(?:[/?#]\S*)?$", re.IGNORECASE)
SCHEME = re.compile(r"^[a-z][a-z0-9+.-]*://", re.IGNORECASE)
EMAIL = re.compile(r"[A-Za-z0-9._%+-]+@(?:[A-Za-z0-9-]+\.)+[A-Za-z]{2,}")
PHONE = re.compile(r"\+?\d[\d\s()\-]{5,}\d")
PHONE_MIN_DIGITS = 7
CONTACT_SEPARATORS = re.compile(r"^[\s,;/|]+$")


def normalize(header):
    return re.sub(r"\s+", " ", str(header or "")).strip().lower()


def cell_text(value):
    if value is None:
        return ""
    if isinstance(value, float) and value.is_integer():
        return str(int(value))
    return str(value).strip()


def find_header(rows):
    known = set().union(*HEADERS.values())
    for index, row in enumerate(rows[:20]):
        names = [normalize(value) for value in row]
        if sum(name in known for name in names) >= 2:
            return index, names
    return None, None


def map_columns(names):
    columns = {}
    for index, name in enumerate(names):
        for field, aliases in HEADERS.items():
            if name in aliases and field not in columns:
                columns[field] = index
    return columns


def extra_columns(names, columns):
    used = set(columns.values())
    extras = {}
    for index, name in enumerate(names):
        if index in used:
            continue
        if not name and columns.get(QUESTION) == index - 1:
            extras[index] = "Ответ на секретный вопрос"
        else:
            extras[index] = name or f"Столбец {get_column_letter(index + 1)}"
    return extras


def split_tags(text):
    return [tag.strip() for tag in TAG_SEPARATORS.split(text) if tag.strip()]


def split_contact(text):
    email_match = EMAIL.search(text)
    email = email_match.group(0) if email_match else ""
    rest = EMAIL.sub(" ", text, count=1)
    phone = ""
    for match in PHONE.finditer(rest):
        if sum(char.isdigit() for char in match.group(0)) >= PHONE_MIN_DIGITS:
            phone = re.sub(r"\s+", " ", match.group(0)).strip()
            rest = rest.replace(match.group(0), " ", 1)
            break
    leftover = "" if CONTACT_SEPARATORS.match(rest) or not rest.strip() else re.sub(r"\s+", " ", rest).strip(" ,;/|")
    return email, phone, leftover


def as_url(site):
    if not site or " " in site or not DOMAIN.match(site):
        return None
    return site if SCHEME.match(site) else f"https://{site}"


def build_item(row, columns, extras):
    def value(field):
        index = columns.get(field)
        return cell_text(row[index]) if index is not None and index < len(row) else ""

    username = value(LOGIN)
    password = value(PASSWORD)
    site = value(SITE)
    contact = value(CONTACT)
    extra_values = [(label, cell_text(row[index]) if index < len(row) else "") for index, label in extras.items()]

    if not any([username, password, site, contact]) and not any(text for _, text in extra_values):
        return None

    email, phone, contact_rest = split_contact(contact)

    notes = []
    for field in (CONTACT, QUESTION):
        text = contact_rest if field == CONTACT else value(field)
        if text:
            notes.append(f"{NOTE_LABELS[field]}: {text}")
    notes.extend(f"{label}: {text}" for label, text in extra_values if text)

    url = as_url(site)
    name = site or username or email or phone or "Без названия"
    return {
        "id": str(uuid.uuid4()),
        "type": 1,
        "name": name,
        "notes": "\n".join(notes) or None,
        "favorite": False,
        "status": value(STATUS) or None,
        "tags": split_tags(value(TAG)),
        "login": {
            "username": username or None,
            "password": password or None,
            "email": email or None,
            "phone": phone or None,
            "totp": None,
            "uris": [{"match": None, "uri": url}] if url else [],
        },
    }


def convert(workbook_path, sheet_names):
    workbook = load_workbook(workbook_path, read_only=True, data_only=True)
    missing = [name for name in sheet_names if name not in workbook.sheetnames]
    if missing:
        workbook.close()
        sys.exit(f"Листы не найдены: {', '.join(missing)}. Есть: {', '.join(workbook.sheetnames)}")
    sheets = [workbook[name] for name in sheet_names]
    items = []
    for sheet in sheets:
        rows = [list(row) for row in sheet.iter_rows(values_only=True)]
        header_index, names = find_header(rows)
        if header_index is None:
            print(f"Лист «{sheet.title}»: строка заголовков не найдена, пропущен", file=sys.stderr)
            continue
        columns = map_columns(names)
        extras = extra_columns(names, columns)
        sheet_items = [item for row in rows[header_index + 1:] if (item := build_item(row, columns, extras))]
        print(f"Лист «{sheet.title}»: {len(sheet_items)} записей", file=sys.stderr)
        items.extend(sheet_items)
    workbook.close()
    return items


def main():
    parser = argparse.ArgumentParser(description="Конвертирует таблицу логинов Excel в JSON-экспорт Bitwarden для импорта в Mnema.")
    parser.add_argument("input", type=Path, help="файл .xlsx")
    parser.add_argument("output", type=Path, nargs="?", help="файл .json, по умолчанию рядом с входным")
    parser.add_argument("--sheet", action="append", help=f"имя листа; можно указать несколько раз, по умолчанию «{DEFAULT_SHEET}»")
    args = parser.parse_args()

    output = args.output or args.input.with_suffix(".bitwarden.json")
    items = convert(args.input, args.sheet or [DEFAULT_SHEET])
    document = {"encrypted": False, "folders": [], "items": items}
    output.write_text(json.dumps(document, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Готово: {len(items)} записей в {output}", file=sys.stderr)
    print("Файл содержит пароли открытым текстом: удалите его после импорта.", file=sys.stderr)


if __name__ == "__main__":
    main()
