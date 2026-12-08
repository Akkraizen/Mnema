import argparse
import json
import re
import sys
import uuid
from pathlib import Path

from openpyxl import load_workbook
from openpyxl.utils import get_column_letter

DEFAULT_SHEET = "Сервера"

NAME = "name"
ADDRESS = "address"
PASSWORD = "password"
LOGIN = "login"
STATUS = "status"
TAG = "tag"
PASSPHRASE = "passphrase"
IP = "ip"
PURPOSE = "purpose"

HEADERS = {
    NAME: {"сервер", "server", "название"},
    ADDRESS: {"адрес", "address", "host", "хост"},
    PASSWORD: {"пароль", "password"},
    LOGIN: {"логин", "login", "username", "user"},
    STATUS: {"статус", "status"},
    TAG: {"тэг", "тег", "тэги", "теги", "tag", "tags"},
    PASSPHRASE: {"passphrase", "пассфраза", "кодовая фраза"},
    IP: {"ip", "ip-адрес", "ip адрес"},
    PURPOSE: {"назначение", "purpose"},
}

NOTE_LABELS = {
    IP: "IP",
    PURPOSE: "Назначение",
}

TAG_SEPARATORS = re.compile(r"[,;\n]")

SCHEME = re.compile(r"^[a-z][a-z0-9+.-]*://", re.IGNORECASE)
HOST_PORT = re.compile(r"^(?P<host>\[[^\]]+\]|[^:\s]+)(?::(?P<port>\d{1,5}))?$")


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


def split_tags(text):
    return [tag.strip() for tag in TAG_SEPARATORS.split(text) if tag.strip()]


def split_address(address):
    if not address:
        return "", None
    without_scheme = SCHEME.sub("", address)
    authority = re.split(r"[/?#]", without_scheme, maxsplit=1)[0]
    authority = authority.rsplit("@", 1)[-1]
    match = HOST_PORT.match(authority)
    if not match:
        return address, None
    port = match.group("port")
    return match.group("host"), port


def build_item(row, columns, extras):
    def value(field):
        index = columns.get(field)
        return cell_text(row[index]) if index is not None and index < len(row) else ""

    name = value(NAME)
    address = value(ADDRESS)
    ip = value(IP)
    username = value(LOGIN)
    password = value(PASSWORD)
    extra_values = [(label, cell_text(row[index]) if index < len(row) else "") for index, label in extras.items()]
    fields = [value(field) for field in HEADERS]

    if not any(fields) and not any(text for _, text in extra_values):
        return None

    host, port = split_address(address)
    if not host and ip:
        host, port = split_address(ip)
        ip = ""

    notes = []
    if address and address not in (host, f"{host}:{port}"):
        notes.append(f"Адрес: {address}")
    for field in (IP, PURPOSE):
        text = ip if field == IP else value(field)
        if text:
            notes.append(f"{NOTE_LABELS[field]}: {text}")
    notes.extend(f"{label}: {text}" for label, text in extra_values if text)

    return {
        "id": str(uuid.uuid4()),
        "type": "server",
        "status": value(STATUS) or None,
        "tags": split_tags(value(TAG)),
        "name": name or host or "Без названия",
        "notes": "\n".join(notes) or None,
        "server": {
            "host": host or None,
            "port": port,
            "username": username or None,
            "password": password or None,
            "privateKey": None,
            "passphrase": value(PASSPHRASE) or None,
            "provider": None,
        },
    }


def convert(workbook_path, sheet_names):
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
        sheet_items = [item for row in rows[header_index + 1:] if (item := build_item(row, columns, extras))]
        print(f"Лист «{sheet.title}»: {len(sheet_items)} серверов", file=sys.stderr)
        items.extend(sheet_items)
    workbook.close()
    return items


def main():
    parser = argparse.ArgumentParser(description="Конвертирует таблицу серверов Excel в JSON-экспорт Bitwarden с серверными записями Mnema.")
    parser.add_argument("input", type=Path, help="файл .xlsx")
    parser.add_argument("output", type=Path, nargs="?", help="файл .json, по умолчанию рядом с входным")
    parser.add_argument("--sheet", action="append", help=f"имя листа; можно указать несколько раз, по умолчанию «{DEFAULT_SHEET}»")
    args = parser.parse_args()

    output = args.output or args.input.with_suffix(".servers.bitwarden.json")
    items = convert(args.input, args.sheet or [DEFAULT_SHEET])
    document = {"encrypted": False, "folders": [], "items": items}
    output.write_text(json.dumps(document, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Готово: {len(items)} серверов в {output}", file=sys.stderr)
    print("Файл содержит пароли открытым текстом: удалите его после импорта.", file=sys.stderr)


if __name__ == "__main__":
    main()
