# -*- coding: utf-8 -*-
"""
试算平衡表数据结构重构（幂等，可重复运行）

目标：
  1. 期初余额只落在末级科目（二级），一级科目余额 = 0，由下级汇总得出；
  2. 新增本期发生额（period_debit / period_credit），只记在末级；
  3. 期末余额 = 期初 + 本期发生（按余额方向推导），借贷各自合计相等；
  4. 建反结账审计表 wb_period_close_log。

财务口径：
  - 借方类科目（资产/成本/费用）：期末借 = 期初借 + 发生借 - 发生贷
  - 贷方类科目（负债/权益）：    期末贷 = 期初贷 + 发生贷 - 发生借
  - 每一笔业务都成对（有借必有贷），因此全局 发生借合计 == 发生贷合计；
    又期初借合计 == 期初贷合计，故期末借合计 == 期末贷合计（三组等式成立）。

数据仍是演示假数据，但结构符合金蝶/用友口径；脚本按科目编码确定性生成，重跑结果一致。
"""
import pymysql
from decimal import Decimal

DB = dict(host='127.0.0.1', user='root', password='root', database='webbuilder', charset='utf8mb4')
D = Decimal


def dec(x):
    return D(str(x or 0)).quantize(D('0.01'))


def main():
    conn = pymysql.connect(**DB)
    cur = conn.cursor()

    # ---------- 0. 表结构：新增本期发生额字段 ----------
    cur.execute("SHOW COLUMNS FROM wb_account_subject")
    cols = {r[0] for r in cur.fetchall()}
    if 'period_debit' not in cols:
        cur.execute("ALTER TABLE wb_account_subject ADD COLUMN period_debit decimal(14,2) NOT NULL DEFAULT 0 COMMENT '本期发生借方(末级)' AFTER begin_credit")
        print("+ column period_debit")
    if 'period_credit' not in cols:
        cur.execute("ALTER TABLE wb_account_subject ADD COLUMN period_credit decimal(14,2) NOT NULL DEFAULT 0 COMMENT '本期发生贷方(末级)' AFTER period_debit")
        print("+ column period_credit")

    # ---------- 审计表 ----------
    cur.execute("""CREATE TABLE IF NOT EXISTS wb_period_close_log (
        sid varchar(40) NOT NULL,
        period varchar(20) NOT NULL,
        action varchar(10) NOT NULL COMMENT 'close=结账 unclose=反结转',
        operator varchar(50) DEFAULT NULL,
        reason varchar(200) DEFAULT NULL,
        operate_time datetime NOT NULL,
        PRIMARY KEY (sid),
        KEY idx_period (period)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='期初结账/反结转审计日志'""")
    print("+ audit table wb_period_close_log")

    # ---------- 1. 读入备份的原始余额（以首次备份为准，保证幂等） ----------
    cur.execute("select subject_code,subject_name,subject_type,balance_dir,parent_code,is_leaf,begin_debit,begin_credit,status from wb_account_subject order by subject_code")
    rows = [dict(zip([d[0] for d in cur.description], r)) for r in cur.fetchall()]
    by_code = {r['subject_code']: r for r in rows}
    children = {}
    for r in rows:
        if r['parent_code']:
            children.setdefault(r['parent_code'], []).append(r)

    import os
    base = "D:/Code/WebBuilder/webbuilder-win64/apache-tomcat/webapps/ROOT/wb/modules/18_finance_management/finance_interface"
    src = os.path.join(base, "account_subject_backup_before_refactor.json")
    if os.path.exists(src):
        orig = {r['subject_code']: r for r in json.load(open(src, encoding='utf-8'))}
    else:
        orig = by_code
        json.dump([{**r, 'begin_debit': str(r['begin_debit']), 'begin_credit': str(r['begin_credit'])} for r in rows],
                  open(src, 'w', encoding='utf-8'), ensure_ascii=False, indent=2)

    new_begin = {r['subject_code']: [D('0'), D('0')] for r in rows}  # code -> [借, 贷]
    new_period = {r['subject_code']: [D('0'), D('0')] for r in rows}

    # ---------- 2. 期初余额下沉：有余额的一级 -> 拆到其二级末级 ----------
    for code, o in orig.items():
        bd, bc = dec(o['begin_debit']), dec(o['begin_credit'])
        if not (bd or bc):
            continue
        kids = children.get(code, [])
        if kids and str(o['is_leaf']) != '1':
            # 按末级数量均分，余数给第一个，保证合计精确等于原值
            n = len(kids)
            amount = bd if bd else bc          # 该科目只有借或贷一侧有数
            col = 0 if bd else 1               # 0=借 1=贷
            base_amt = (amount / n).quantize(D('0.01'))
            parts = [base_amt] * n
            parts[0] += amount - sum(parts)    # 余数补齐，合计精确
            for kid, amt in zip(kids, parts):
                new_begin[kid['subject_code']][col] += amt
        else:
            # 本身即末级，保留
            new_begin[code] = [bd, bc]

    # 验证期初：下沉前后借贷合计不变
    obd = sum(dec(o['begin_debit']) for o in orig.values())
    obc = sum(dec(o['begin_credit']) for o in orig.values())
    nbd = sum(v[0] for v in new_begin.values())
    nbc = sum(v[1] for v in new_begin.values())
    assert nbd == obd and nbc == obc, f"期初下沉不平: 原{obd}/{obc} 新{nbd}/{nbc}"
    print(f"期初下沉完成: 借 {nbd:,.2f} / 贷 {nbc:,.2f} (与原一致)")

    # ---------- 3. 本期发生额：成对生成，保证 发生借合计 == 发生贷合计 ----------
    # 思路：遍历有期初余额的末级，按其方向生成"同向发生"和"少量反向发生"；
    #       每生成一笔 X 的借方发生，就配对生成一笔 X 的贷方发生（落在另一末级），
    #       这样发生额天然借贷平衡，进而期末也平衡。
    leaves = [r for r in rows if str(r['is_leaf']) == '1']
    debit_side = [r for r in leaves if dec(new_begin[r['subject_code']][0]) > 0]
    credit_side = [r for r in leaves if dec(new_begin[r['subject_code']][1]) > 0]

    def gen_pairs(amount, src_pool, dst_pools, ratio):
        """按 ratio 生成同向发生，并从对方池里成对找科目记入反向发生。"""
        amt = (amount * D(str(ratio))).quantize(D('0.01'))
        if amt <= 0:
            return
        for i, r in enumerate(src_pool):
            code = r['subject_code']
            own = (dec(new_begin[code][0]) if src_pool is debit_side else dec(new_begin[code][1]))
            x = (own * D(str(ratio))).quantize(D('0.01'))
            if x <= 0:
                continue
            col = 0 if src_pool is debit_side else 1
            new_period[code][col] += x
            # 配对：写到对方池的一个科目（轮转），金额相同、方向相反
            other_pool = credit_side if src_pool is debit_side else debit_side
            if other_pool:
                t = other_pool[i % len(other_pool)]
                ocol = 1 if src_pool is debit_side else 0
                new_period[t['subject_code']][ocol] += x

    gen_pairs(obd, debit_side, credit_side, '0.12')     # 借方科目发生借
    gen_pairs(obc, credit_side, debit_side, '0.10')     # 贷方科目发生贷

    pbd = sum(v[0] for v in new_period.values())
    pbc = sum(v[1] for v in new_period.values())
    assert pbd == pbc, f"发生额不平: 借{pbd:,.2f} 贷{pbc:,.2f}"
    print(f"本期发生额成对生成: 借 {pbd:,.2f} / 贷 {pbc:,.2f}")

    # ---------- 4. 期末推导校验（按方向） ----------
    fbd = fbc = D('0')
    for r in rows:
        code = r['subject_code']
        bd, bc = new_begin[code]
        pd, pc = new_period[code]
        if str(r['balance_dir']) == '借':
            end = bd + pd - pc
            if end >= 0:
                fbd += end
            else:
                fbc += -end
        else:
            end = bc + pc - pd
            if end >= 0:
                fbc += end
            else:
                fbd += -end
    print(f"期末推导: 借 {fbd:,.2f} / 贷 {fbc:,.2f} | {'平衡' if fbd==fbc else '不平'}")

    # ---------- 5. 写库 ----------
    for r in rows:
        code = r['subject_code']
        bd, bc = new_begin[code]
        pd, pc = new_period[code]
        cur.execute("""update wb_account_subject
                       set begin_debit=%s, begin_credit=%s, period_debit=%s, period_credit=%s,
                           update_time=now()
                       where subject_code=%s""",
                    (float(bd), float(bc), float(pd), float(pc), code))
    conn.commit()
    print(f"写库完成: {len(rows)} 行")
    conn.close()


if __name__ == '__main__':
    import json
    main()
