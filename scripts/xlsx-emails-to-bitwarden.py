import argparse
import json
import re
import sys
import uuid
from pathlib import Path

from openpyxl import load_workbook
from openpyxl.utils import get_column_letter

DEFAULT_SHEET = "Почты"

ADDRESS = "address"
PASSWORD = "password"
OWNER = "owner"
SITE = "site"

LOGIN_TAG = "Почта"

PROVIDER_SITES = {
    "gmail.com": "https://google.com",
    "googlemail.com": "https://google.com",
    "yandex.ru": "https://yandex.ru",
    "ya.ru": "https://yandex.ru",
    "yandex.com": "https://yandex.com",
    "mail.ru": "https://mail.ru",
    "inbox.ru": "https://mail.ru",
    "list.ru": "https://mail.ru",
    "bk.ru": "https://mail.ru",
    "internet.ru": "https://mail.ru",
    "rambler.ru": "https://rambler.ru",
    "outlook.com": "https://live.com",
    "hotmail.com": "https://live.com",
    "live.com": "https://live.com",
    "icloud.com": "https://icloud.com",
    "me.com": "https://icloud.com",
    "proton.me": "https://proton.me",
    "protonmail.com": "https://proton.me",
    "yahoo.com": "https://yahoo.com",
}

HEADERS = {
    ADDRESS: {"название почты", "почта", "адрес почты", "email", "e-mail", "адрес"},
    PASSWORD: {"пароль", "password"},
    OWNER: {"имя и фамилия регистратора", "регистратор", "имя и фамилия", "владелец"},
    SITE: {"сайт", "сайт провайдера", "провайдер", "сервис", "url", "site", "provider"},
}

SCHEME = re.compile(r"^[a-z][a-z0-9+.-]*://", re.IGNORECASE)
DOMAIN = re.compile(r"^(?:[a-z0-9-]+\.)+[a-z]{2,}$", re.IGNORECASE)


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
    return {index: name or f"Столбец {get_column_letter(index + 1)}" for index, name in enumerate(names) if index not in used}


def as_url(site):
    site = site.strip()
    if not site or " " in site:
        return None
    return site if SCHEME.match(site) else f"https://{site}"


def provider_site(address, site):
    explicit = as_url(site)
    if explicit:
        return explicit
    domain = address.rpartition("@")[2].strip().lower()
    if not DOMAIN.match(domain):
        return None
    return PROVIDER_SITES.get(domain, f"https://{domain}")


def mailbox_item(address, password, url, notes):
    return {
        "id": str(uuid.uuid4()),
        "type": "email",
        "name": address,
        "notes": notes,
        "email": {
            "address": address,
            "password": password or None,
            "provider": None,
            "urls": [url] if url else [],
        },
    }


def login_item(address, password, url, notes):
    return {
        "id": str(uuid.uuid4()),
        "type": 1,
        "name": address,
        "notes": notes,
        "favorite": False,
        "status": None,
        "tags": [LOGIN_TAG],
        "login": {
            "username": address,
            "password": password or None,
            "email": address,
            "phone": None,
            "totp": None,
            "uris": [{"match": None, "uri": url}] if url else [],
        },
    }


def build_item(row, columns, extras, sheet_title, row_number, as_login):
    def value(field):
        index = columns.get(field)
        return cell_text(row[index]) if index is not None and index < len(row) else ""

    address = value(ADDRESS)
    password = value(PASSWORD)
    owner = value(OWNER)
    extra_values = [(label, cell_text(row[index]) if index < len(row) else "") for index, label in extras.items()]

    if not address:
        if password or owner or any(text for _, text in extra_values):
            print(f"Лист «{sheet_title}», строка {row_number}: нет адреса почты, пропущена", file=sys.stderr)
        return None

    notes = []
    if owner:
        notes.append(f"Регистратор: {owner}")
    notes.extend(f"{label}: {text}" for label, text in extra_values if text)

    url = provider_site(address, value(SITE))
    if not url:
        print(f"Лист «{sheet_title}», строка {row_number}: не удалось определить сайт провайдера для «{address}»", file=sys.stderr)

    make = login_item if as_login else mailbox_item
    return make(address, password, url, "\n".join(notes) or None)


def convert(workbook_path, sheet_names, as_login):
    workbook = load_workbook(workbook_path, read_only=True, data_only=True)
    missing = [name for name in sheet_names if name not in workbook.sheetnames]
    if missing:
        workbook.close()
        sys.exit(f"Листы не найдены: {', '.join(missing)}. Есть: {', '.join(workbook.sheetnames)}")
    items = []
    for sheet in (workbook[name] for name in sheet_names):
        rows = [list(row) for row in sheet.iter_rows(values_only=True)]
        header_index, names = find_header(rows)
        if header_index is None:
            print(f"Лист «{sheet.title}»: строка заголовков не найдена, пропущен", file=sys.stderr)
            continue
        columns = map_columns(names)
        extras = extra_columns(names, columns)
        sheet_items = []
        for offset, row in enumerate(rows[header_index + 1:]):
            item = build_item(row, columns, extras, sheet.title, header_index + offset + 2, as_login)
            if item:
                sheet_items.append(item)
        print(f"Лист «{sheet.title}»: почт — {len(sheet_items)}", file=sys.stderr)
        items.extend(sheet_items)
    workbook.close()
    return items


def main():
    parser = argparse.ArgumentParser(description="Конвертирует таблицу почт Excel в JSON-экспорт Bitwarden: почтовые ящики Mnema или, с --logins, логины.")
    parser.add_argument("input", type=Path, help="файл .xlsx")
    parser.add_argument("output", type=Path, nargs="?", help="файл .json, по умолчанию рядом с входным")
    parser.add_argument("--sheet", action="append", help=f"имя листа; можно указать несколько раз, по умолчанию «{DEFAULT_SHEET}»")
    parser.add_argument("--logins", action="store_true", help=f"записать почты как логины с тегом «{LOGIN_TAG}», а не как почтовые ящики")
    args = parser.parse_args()

    suffix = ".email-logins.bitwarden.json" if args.logins else ".emails.bitwarden.json"
    output = args.output or args.input.with_suffix(suffix)
    items = convert(args.input, args.sheet or [DEFAULT_SHEET], args.logins)
    document = {"encrypted": False, "folders": [], "items": items}
    output.write_text(json.dumps(document, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Готово: почт — {len(items)}, файл {output}", file=sys.stderr)
    print("Файл содержит пароли открытым текстом: удалите его после импорта.", file=sys.stderr)


if __name__ == "__main__":
    main()
