# -*- coding: utf-8 -*-
"""同步供应商期初前：备份科目表余额。"""
import json
import os
from datetime import datetime

import pymysql

BASE = os.path.dirname(os.path.abspath(__file__))


def default(o):
    if hasattr(o, "isoformat"):
        return o.isoformat()
    if hasattr(o, "__float__"):
        return float(o)
    return str(o)


def main():
    conn = pymysql.connect(host="localhost", user="root", password="root",
                           database="webbuilder", charset="utf8mb4",
                           cursorclass=pymysql.cursors.DictCursor)
    try:
        with conn.cursor() as cur:
            cur.execute("select * from wb_account_subject order by subject_code")
            rows = cur.fetchall()
    finally:
        conn.close()
    name = "account_subject_backup_before_sync_%s.json" % datetime.now().strftime("%Y%m%d_%H%M%S")
    path = os.path.join(BASE, name)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(rows, f, ensure_ascii=False, indent=1, default=default)
    print("backup:", path, "rows:", len(rows))


if __name__ == "__main__":
    main()
