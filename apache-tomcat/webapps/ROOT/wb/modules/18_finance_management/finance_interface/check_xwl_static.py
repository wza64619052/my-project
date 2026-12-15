# -*- coding: utf-8 -*-
"""静态校验：XWL YAML 解析 + serverScript JS 语法 + 工具栏结构。"""
import os
import subprocess
import tempfile

import yaml

BASE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
NODE = os.path.join(os.environ.get("USERPROFILE", "C:/Users/Chen"),
                    ".workbuddy/binaries/node/versions/22.23.4-6/node.exe")

FILES = [
    "period_account_opening/trial_balance.xwl",
    "period_account_opening/trial_balance/actions.xwl",
    "period_account_opening/opening_data.xwl",
]


def check_js(src):
    fd, path = tempfile.mkstemp(suffix=".js")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            f.write(src)
        r = subprocess.run([NODE, "--check", path], capture_output=True, text=True)
        return r.returncode == 0, r.stderr.strip()
    finally:
        os.remove(path)


def main():
    for rel in FILES:
        p = os.path.join(BASE, rel)
        with open(p, encoding="utf-8") as f:
            d = yaml.safe_load(f)
        print("YAML OK", rel)
        ss = (d.get("properties") or {}).get("serverScript")
        if ss:
            ok, err = check_js(ss)
            print("  serverScript", "OK" if ok else "FAIL " + err)

    with open(os.path.join(BASE, "period_account_opening/trial_balance.xwl"), encoding="utf-8") as f:
        d = yaml.safe_load(f)
    items = d["items"][0]["items"][0]["items"]
    cids = [it.get("properties", {}).get("cid") for it in items if it.get("cls") == "Wb.Item"]
    print("toolbar cids:", cids)
    assert "syncBtn" in cids, "缺少同步按钮"

    with open(os.path.join(BASE, "period_account_opening/trial_balance_page.js"), encoding="utf-8") as f:
        js = f.read()
    assert "syncSupplierOpening" in js and "wb_opening_supplier_ver" in js
    with open(os.path.join(BASE, "financial_reports/report_page.js"), encoding="utf-8") as f:
        js = f.read()
    assert "wb_opening_supplier_ver" in js and "setOpening" in js
    with open(os.path.join(BASE, "financial_reports/finance_data.js"), encoding="utf-8") as f:
        js = f.read()
    assert "setOpening" in js and "stockAdd" in js
    print("联动标记检查 OK")


if __name__ == "__main__":
    main()
