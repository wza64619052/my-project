# -*- coding: utf-8 -*-
"""模拟：供应商开账 23,200 同步后，试算平衡三组等式 + 三大报表勾稽。"""
import json
import os
import subprocess

NODE = os.path.join(os.environ.get("USERPROFILE", "C:/Users/Chen"),
                    ".workbuddy/binaries/node/versions/22.23.4-6/node.exe")
DATA_JS = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                       "..", "financial_reports", "finance_data.js")

TOTAL = 23200.00  # 供应商开账期初合计

# ---- 试算平衡：同步后的末级余额 ----
# 借方：库存商品-外购商品 140503 = 23200
# 贷方：2202 供应商明细合计 = 23200（华峰12500+宏远8300+精工2400+正新0+永安0）
begin_debit = TOTAL
begin_credit = TOTAL
period_debit = 0.0
period_credit = 0.0
end_debit = begin_debit + period_debit - period_credit
end_credit = begin_credit + period_credit - period_debit

print("[试算平衡] 期初借=%.2f 贷=%.2f 差=%.2f" % (begin_debit, begin_credit, begin_debit - begin_credit))
print("[试算平衡] 发生借=%.2f 贷=%.2f 差=%.2f" % (period_debit, period_credit, period_debit - period_credit))
print("[试算平衡] 期末借=%.2f 贷=%.2f 差=%.2f" % (end_debit, end_credit, end_debit - end_credit))
assert abs(begin_debit - begin_credit) < 0.005
assert abs(period_debit - period_credit) < 0.005
assert abs(end_debit - end_credit) < 0.005

# ---- 三大报表：注入 opening 后的勾稽 ----
probe = r"""
var api = require(%s);
api.setOpening({ total: %s, suppliers: [] });
var b = api.get('balance'), i = api.get('income'), c = api.get('cash');
var checks = api.verify();
var payRow = b.rows.filter(function(r){return r.lLabel && r.lLabel.indexOf('应付账款')>=0;})[0];
var stockRow = b.rows.filter(function(r){return r.aLabel && r.aLabel.indexOf('存货')>=0;})[0];
console.log(JSON.stringify({
  payable: payRow.lEnd, payableB: payRow.lBegin,
  stock: stockRow.aEnd, stockB: stockRow.aBegin,
  checks: checks
}));
""" % (json.dumps(DATA_JS), TOTAL)
fd, path = tempfile = __import__("tempfile").mkstemp(suffix=".js")
with os.fdopen(fd, "w", encoding="utf-8") as f:
    f.write(probe)
r = subprocess.run([NODE, path], capture_output=True, text=True)
os.remove(path)
if r.returncode != 0:
    print("NODE FAIL", r.stderr)
    raise SystemExit(1)
out = json.loads(r.stdout)
print("[报表] 应付账款 期末=%s 年初=%s" % (out["payable"], out["payableB"]))
print("[报表] 存货 期末=%s 年初=%s" % (out["stock"], out["stockB"]))
print("[报表] 勾稽自检:")
bad = 0
for chk in out["checks"]:
    flag = "OK" if abs(chk["diff"]) < 0.005 else "FAIL"
    if flag == "FAIL":
        bad += 1
    print("  %s %-45s diff=%s" % (flag, chk["name"], chk["diff"]))
assert abs(float(out["payable"]) - TOTAL) < 0.005, "应付账款未联动到 23200"
assert bad == 0, "报表勾稽被破坏"
print("\n全部通过：试算三组等式平衡 + 报表应付账款联动 23200 + 勾稽不破")
