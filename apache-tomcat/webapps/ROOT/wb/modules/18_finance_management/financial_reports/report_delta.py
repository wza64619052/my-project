# -*- coding: utf-8 -*-
"""
三大报表 + 供应商开账 增量脚本（只改差异，可重复执行，幂等）。

设计：
- 变更写进 JSON 清单（changes.json），便于版本管理与审计；
  默认 dry-run 只预览将改什么，加 --apply 才真正写库。
- 报表明细：对比当前值，相同 SKIP、不同 UPDATE、不存在 INSERT（幂等）。
- 供应商期初：按唯一键(period, supplier_code) UPSERT（幂等）。
- 数据只落在三张报表事实表 / wb_supplier_opening，视图自动重算，报表无需重启。
- 表名走白名单，金额用 %s 参数化，杜绝 SQL 拼接。

用法：
  python report_delta.py --file changes.json            # 预览
  python report_delta.py --file changes.json --apply    # 执行
  python report_delta.py --verify                       # 只校验三视图勾稽
"""
import os
import sys
import json
import argparse
import pymysql
from decimal import Decimal

BASE = os.path.dirname(os.path.abspath(__file__))

# 表名白名单：绝不允许外部传入表名直接拼进 SQL
TABLES = {
    'cash': 'wb_report_cash',
    'income': 'wb_report_income',
    'balance': 'wb_report_balance',
    'wb_report_cash': 'wb_report_cash',
    'wb_report_income': 'wb_report_income',
    'wb_report_balance': 'wb_report_balance',
}
TERMS = ('cur', 'pre')


def connect():
    return pymysql.connect(host='localhost', user='root', password='root',
                           database='webbuilder', charset='utf8mb4')


def d(x):
    return Decimal(str(x))


def apply_report_item(cur, period, item, stats):
    """单个报表明细项的增量写入：SKIP / UPDATE / INSERT"""
    table_ref = str(item.get('table', ''))
    if table_ref not in TABLES:
        stats['error'].append('未知报表表: %s' % table_ref)
        return
    table = TABLES[table_ref]
    key = str(item.get('item_key', ''))
    term = str(item.get('term', ''))
    if not key or term not in TERMS or 'amount' not in item:
        stats['error'].append('报表项参数不完整: %s' % item)
        return
    amount = d(item['amount'])

    cur.execute(
        "SELECT id, amount FROM %s WHERE period=%%s AND item_key=%%s AND term=%%s"
        % table, (period, key, term))
    row = cur.fetchone()
    label = '%s/%s/%s' % (table_ref, key, term)
    if row:
        old = Decimal(str(row[1]))
        if old == amount:
            stats['skip'].append('%s = %s（无变化）' % (label, old))
            return
        cur.execute("UPDATE %s SET amount=%%s WHERE id=%%s" % table, (amount, row[0]))
        stats['update'].append('%s: %s -> %s' % (label, old, amount))
    else:
        cur.execute(
            "INSERT INTO %s (period,item_key,item_name,term,amount,remark) "
            "VALUES (%%s,%%s,%%s,%%s,%%s,%%s)"
            % table,
            (period, key, str(item.get('item_name', key)), term, amount, '增量脚本新增'))
        stats['insert'].append('%s = %s（新增）' % (label, amount))


def apply_supplier(cur, period, sup, stats):
    """供应商开账期初 UPSERT（幂等）"""
    code = str(sup.get('code', ''))
    if not code or 'payable' not in sup:
        stats['error'].append('供应商参数不完整: %s' % sup)
        return
    name = str(sup.get('name', ''))
    payable = d(sup['payable'])
    cur.execute(
        "SELECT supplier_name, init_payable FROM wb_supplier_opening "
        "WHERE period=%s AND supplier_code=%s", (period, code))
    row = cur.fetchone()
    label = '供应商 %s(%s)' % (code, name)
    if row:
        old_name, old_amt = str(row[0]), Decimal(str(row[1]))
        if old_name == name and old_amt == payable:
            stats['skip'].append('%s = %s（无变化）' % (label, old_amt))
            return
        cur.execute(
            "UPDATE wb_supplier_opening SET supplier_name=%s, init_payable=%s, update_time=now() "
            "WHERE period=%s AND supplier_code=%s", (name, payable, period, code))
        stats['update'].append(
            '%s: %s/%s -> %s/%s' % (label, old_name, old_amt, name, payable))
    else:
        cur.execute(
            "INSERT INTO wb_supplier_opening (sid,period,supplier_code,supplier_name,init_payable,remark,create_time,update_time) "
            "VALUES (UUID(),%s,%s,%s,%s,%s,now(),now())",
            (period, code, name, payable, '增量脚本新增'))
        stats['insert'].append('%s = %s（新增）' % (label, payable))


def verify(cur):
    """三视图勾稽校验，返回 [(名称, diff, 是否OK)]"""
    checks = []
    cur.execute("SELECT aEnd,lEnd,aBegin,lBegin FROM v_report_balance WHERE seq=21")
    r = cur.fetchone()
    if not r:
        return [('视图可用', None, False)]
    def f(x): return float(x or 0)
    checks.append(('期末 资产=负债+权益', round(f(r[0]) - f(r[1]), 2), True))
    checks.append(('年初 资产=负债+权益', round(f(r[2]) - f(r[3]), 2), True))
    for key, sql, calc in [
        ('现金流 期末=期初+净增',
         "SELECT item_key,cur FROM v_report_cash WHERE item_key IN ('endCash','beginCash','netAdd')", None),
        ('利润表 净利润=利润总额-所得税',
         "SELECT item_key,cur FROM v_report_income WHERE item_key IN ('netProfit','totalProfit','incomeTax')", None),
    ]:
        cur.execute(sql)
        m = dict(cur.fetchall())
        if key.startswith('现金流'):
            diff = round(f(m.get('endCash')) - f(m.get('beginCash')) - f(m.get('netAdd')), 2)
        else:
            diff = round(f(m.get('netProfit')) - f(m.get('totalProfit')) + f(m.get('incomeTax')), 2)
        checks.append((key, diff, True))
    cur.execute("SELECT cur FROM v_report_cash WHERE item_key='endCash'")
    cash_end = cur.fetchone()[0]
    cur.execute("SELECT aEnd FROM v_report_balance WHERE aLabel='　货币资金'")
    cash_bs = cur.fetchone()[0]
    checks.append(('跨表 货币资金=现金流期末', round(f(cash_bs) - f(cash_end), 2), True))
    cur.execute("SELECT lEnd FROM v_report_balance WHERE lLabel='　应付账款'")
    payable = cur.fetchone()[0]
    cur.execute("SELECT COALESCE(SUM(init_payable),0) FROM wb_supplier_opening WHERE period='2026-11'")
    opening = cur.fetchone()[0]
    checks.append(('应付账款=供应商期初合计', round(f(payable) - f(opening), 2), True))
    # 归一 ok：diff 需为 0
    return [(n, df, abs(df or 0) < 0.01) for n, df, _ in checks]


def main():
    ap = argparse.ArgumentParser(description='三大报表增量脚本（默认预览，--apply 才写库）')
    ap.add_argument('--file', help='变更清单 JSON 路径')
    ap.add_argument('--apply', action='store_true', help='真正写入数据库')
    ap.add_argument('--verify', action='store_true', help='只校验三视图勾稽')
    args = ap.parse_args()

    conn = connect()
    cur = conn.cursor()

    if args.verify:
        rows = verify(cur)
        print('\n== 勾稽校验 ==')
        for name, diff, ok in rows:
            print('  %-30s diff=%s %s' % (name, diff, 'OK' if ok else 'FAIL'))
        conn.close()
        return 0 if all(ok for _, _, ok in rows) else 1

    if not args.file:
        print('请指定 --file changes.json，或使用 --verify。')
        conn.close()
        return 2

    with open(args.file, encoding='utf-8') as fobj:
        plan = json.load(fobj)
    period = str(plan.get('period', '2026-11'))
    items = plan.get('report_items', [])
    suppliers = plan.get('suppliers', [])

    stats = {'skip': [], 'update': [], 'insert': [], 'error': []}
    for it in items:
        apply_report_item(cur, period, it, stats)
    for sp in suppliers:
        apply_supplier(cur, period, sp, stats)

    print('== 增量计划（期间 %s）%s ==' % (period, '' if args.apply else ' [预览 dry-run]'))
    for kind in ('skip', 'update', 'insert', 'error'):
        for line in stats[kind]:
            print('  [%s] %s' % (kind.upper(), line))
    total_change = len(stats['update']) + len(stats['insert'])
    print('\n变更 %d 项，跳过 %d 项，错误 %d 项。' %
          (total_change, len(stats['skip']), len(stats['error'])))

    if args.apply and not stats['error']:
        conn.commit()
        print('\n已写入数据库。视图自动重算，报表刷新即可见最新数据。')
        if suppliers and (stats['update'] or stats['insert']):
            print('提示：供应商期初变化后，请到「试算平衡表」点一次"同步供应商期初"，保持科目表一致。')
        print()
        rows = verify(cur)
        for name, diff, ok in rows:
            print('  勾稽 %-28s diff=%s %s' % (name, diff, 'OK' if ok else 'FAIL'))
    else:
        conn.rollback()
        if not args.apply:
            print('这是预览；确认无误后加 --apply 执行。')
    conn.close()
    return 0 if not stats['error'] else 1


if __name__ == '__main__':
    sys.exit(main())
