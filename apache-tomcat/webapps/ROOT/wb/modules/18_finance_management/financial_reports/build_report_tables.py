# -*- coding: utf-8 -*-
"""
第一步：把原 finance_data.js 里的演示假数据，转成真实数据库表并存到库里。

三张报表各建一张对应的库表：
  - wb_report_cash     现金流量表明细数据
  - wb_report_income   利润表明细数据
  - wb_report_balance  资产负债表明细数据

每张表存原子明细项（本期 cur / 上期 pre 各一行），合计/净额/倒挤一律不落库，
交给后面的视图计算，保证数据只有一处来源、勾稽由视图保证。
"""
import os
import pymysql
from decimal import Decimal

PERIOD = '2026-11'
LABEL = {
    # 现金流量表
    'saleCash': '销售商品、提供劳务收到的现金', 'taxReturn': '收到的税费返还',
    'otherOpIn': '收到其他与经营活动有关的现金', 'buyCash': '购买商品、接受劳务支付的现金',
    'salaryCash': '支付给职工以及为职工支付的现金', 'taxPaid': '支付的各项税费',
    'otherOpOut': '支付其他与经营活动有关的现金', 'investBack': '收回投资收到的现金',
    'investIncome': '取得投资收益收到的现金', 'fixedDispose': '处置固定资产无形资产收到的现金净额',
    'fixedBuy': '购建固定资产无形资产支付的现金', 'investPay': '投资支付的现金',
    'borrowIn': '取得借款收到的现金', 'debtPay': '偿还债务支付的现金',
    'dividendPay': '分配股利利润或偿付利息支付的现金', 'fx': '汇率变动对现金的影响',
    'beginCash': '期初现金及现金等价物余额',
    # 利润表
    'mainIncome': '主营业务收入', 'otherIncome': '其他业务收入',
    'mainCost': '主营业务成本', 'otherCost': '其他业务成本',
    'taxSur': '税金及附加', 'sellExp': '销售费用', 'manageExp': '管理费用',
    'financeExp': '财务费用', 'assetLoss': '资产减值损失',
    'fairValue': '公允价值变动收益', 'investIncome': '投资收益(利润表)',
    'nonOpIn': '营业外收入', 'nonOpOut': '营业外支出', 'taxRate': '所得税率',
    # 资产负债表
    'tradeFin': '交易性金融资产', 'notesRecv': '应收票据', 'accountsRecv': '应收账款',
    'prepay': '预付款项', 'otherRecv': '其他应收款', 'stockBase': '存货(基础值)',
    'fixedAsset': '固定资产', 'intangible': '无形资产', 'longDeferred': '长期待摊费用',
    'shortLoan': '短期借款', 'notesPay': '应付票据', 'accountsPayBase': '应付账款(基础值)',
    'advance': '预收款项', 'salaryPay': '应付职工薪酬', 'taxPay': '应交税费',
    'otherPay': '其他应付款', 'longLoan': '长期借款', 'paidCapital': '实收资本',
    'capitalReserve': '资本公积', 'surplusReserve': '盈余公积',
}

CASH = {
    'saleCash': (9200000, 8100000), 'taxReturn': (45000, 30000),
    'otherOpIn': (88000, 60000), 'buyCash': (5600000, 5900000),
    'salaryCash': (1350000, 1200000), 'taxPaid': (480000, 410000),
    'otherOpOut': (320000, 280000), 'investBack': (200000, 100000),
    'investIncome': (68000, 40000), 'fixedDispose': (30000, 12000),
    'fixedBuy': (520000, 380000), 'investPay': (300000, 200000),
    'borrowIn': (1500000, 1000000), 'debtPay': (900000, 700000),
    'dividendPay': (180000, 120000), 'fx': (0, 0), 'beginCash': (820000, 668000),
}
INCOME = {
    'mainIncome': (8600000, 7200000), 'otherIncome': (240000, 180000),
    'mainCost': (5900000, 5000000), 'otherCost': (150000, 120000),
    'taxSur': (96000, 82000), 'sellExp': (420000, 360000),
    'manageExp': (580000, 510000), 'financeExp': (45000, 38000),
    'assetLoss': (30000, 20000), 'fairValue': (0, 0),
    'investIncome': (68000, 52000), 'nonOpIn': (35000, 22000),
    'nonOpOut': (18000, 12000), 'taxRate': (0.25, 0.25),
}
BALANCE = {
    'tradeFin': (80000, 100000), 'notesRecv': (210000, 180000),
    'accountsRecv': (1860000, 1520000), 'prepay': (156000, 130000),
    'otherRecv': (92000, 75000), 'stockBase': (2480000, 2150000),
    'fixedAsset': (3650000, 3420000), 'intangible': (480000, 500000),
    'longDeferred': (75000, 90000), 'shortLoan': (800000, 700000),
    'notesPay': (180000, 150000), 'accountsPayBase': (1420000, 1180000),
    'advance': (230000, 190000), 'salaryPay': (165000, 140000),
    'taxPay': (98000, 82000), 'otherPay': (87600, 73000),
    'longLoan': (1200000, 1000000), 'paidCapital': (2000000, 2000000),
    'capitalReserve': (500000, 500000), 'surplusReserve': (180000, 150000),
}

TABLES = [
    ('wb_report_cash', '现金流量表明细数据', CASH),
    ('wb_report_income', '利润表明细数据', INCOME),
    ('wb_report_balance', '资产负债表明细数据', BALANCE),
]

conn = pymysql.connect(host='localhost', user='root', password='root',
                       database='webbuilder', charset='utf8mb4')
cur = conn.cursor()
for table, comment, data in TABLES:
    cur.execute("""
    CREATE TABLE IF NOT EXISTS %s (
      id        bigint NOT NULL AUTO_INCREMENT,
      period    varchar(20)   NOT NULL COMMENT '会计期间',
      item_key  varchar(40)   NOT NULL COMMENT '报表项目标识',
      item_name varchar(100)  DEFAULT NULL COMMENT '报表项目名称',
      term      varchar(10)   NOT NULL COMMENT 'cur=本期/期末, pre=上期/年初',
      amount    decimal(14,4) NOT NULL DEFAULT 0 COMMENT '金额',
      remark    varchar(200)  DEFAULT NULL,
      PRIMARY KEY (id),
      UNIQUE KEY uk_report_item (period, item_key, term)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='%s'
    """ % (table, comment))
    cur.execute("DELETE FROM %s WHERE period=%%s" % table, (PERIOD,))
    rows = []
    for key, (c, p) in data.items():
        rows.append((PERIOD, key, LABEL.get(key, key), 'cur', Decimal(str(c)), '本期/期末'))
        rows.append((PERIOD, key, LABEL.get(key, key), 'pre', Decimal(str(p)), '上期/年初'))
    cur.executemany(
        "INSERT INTO %s (period,item_key,item_name,term,amount,remark) VALUES (%%s,%%s,%%s,%%s,%%s,%%s)" % table,
        rows)
    conn.commit()
    cur.execute("SELECT COUNT(*) FROM %s WHERE period=%%s" % table, (PERIOD,))
    print('%s : %d rows' % (table, cur.fetchone()[0]))

# 汇总确认
print('\n== 落库汇总 ==')
for table, _, _ in TABLES:
    cur.execute("SELECT COUNT(*), SUM(amount) FROM %s WHERE period=%%s AND term='cur'" % table, (PERIOD,))
    cnt, total = cur.fetchone()
    print('%s 本期明细 %d 项, 合计 %s' % (table, cnt, total))
conn.close()
print('\n三张报表库表已建立并落库完成。')
