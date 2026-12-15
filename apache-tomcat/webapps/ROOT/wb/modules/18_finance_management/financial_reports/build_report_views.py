# -*- coding: utf-8 -*-
"""
第二步：基于三张报表库表建立 MySQL 视图。

- v_report_cash   现金流量表：视图内算小计/净额/期末余额
- v_report_income 利润表：视图内算营业收入/营业利润/利润总额/所得税/净利润
- v_report_balance 资产负债表：视图内算各级合计、未分配利润倒挤，
                    并联动 v_report_cash 的货币资金、wb_supplier_opening 的应付账款/存货

数据只在三张库表里存一份，合计与勾稽全部由视图实时计算。
"""
import pymysql

PERIOD = '2026-11'

conn = pymysql.connect(host='localhost', user='root', password='root',
                       database='webbuilder', charset='utf8mb4')
cur = conn.cursor()

def pivot(table, keys):
    """把 项目×两期 的长表转成一行宽表：c_xxx=本期, p_xxx=上期"""
    cols = []
    for k in keys:
        cols.append(f"MAX(CASE WHEN term='pre' AND item_key='{k}' THEN amount END) AS p_{k}")
        cols.append(f"MAX(CASE WHEN term='cur' AND item_key='{k}' THEN amount END) AS c_{k}")
    return f"SELECT {', '.join(cols)} FROM {table} WHERE period='{PERIOD}'"

def union_lines(lines, alias):
    parts = []
    for seq, key, level, label, c, p in lines:
        cv, pv = c or 'NULL', p or 'NULL'
        if label is not None:
            label_sql = "'%s'" % label.replace("'", "''")
        else:
            label_sql = 'NULL'
        parts.append(f"SELECT {seq} AS seq, '{key}' AS item_key, {level} AS level, "
                     f"{label_sql} AS label, {cv} AS cur, {pv} AS pre FROM {alias}")
    return "\nUNION ALL\n".join(parts)

# ---------------- 现金流量表视图 ----------------
cash_keys = ['saleCash','taxReturn','otherOpIn','buyCash','salaryCash','taxPaid','otherOpOut',
             'investBack','investIncome','fixedDispose','fixedBuy','investPay','borrowIn',
             'debtPay','dividendPay','fx','beginCash']
cash_base = pivot('wb_report_cash', cash_keys)
cash_calc = f"""
  SELECT b.*,
    ROUND(c_saleCash+c_taxReturn+c_otherOpIn,2) AS c_opIn,
    ROUND(p_saleCash+p_taxReturn+p_otherOpIn,2) AS p_opIn,
    ROUND(c_buyCash+c_salaryCash+c_taxPaid+c_otherOpOut,2) AS c_opOut,
    ROUND(p_buyCash+p_salaryCash+p_taxPaid+p_otherOpOut,2) AS p_opOut,
    ROUND(c_saleCash+c_taxReturn+c_otherOpIn-c_buyCash-c_salaryCash-c_taxPaid-c_otherOpOut,2) AS c_opNet,
    ROUND(p_saleCash+p_taxReturn+p_otherOpIn-p_buyCash-p_salaryCash-p_taxPaid-p_otherOpOut,2) AS p_opNet,
    ROUND(c_investBack+c_investIncome+c_fixedDispose,2) AS c_invIn,
    ROUND(p_investBack+p_investIncome+p_fixedDispose,2) AS p_invIn,
    ROUND(c_fixedBuy+c_investPay,2) AS c_invOut,
    ROUND(p_fixedBuy+p_investPay,2) AS p_invOut,
    ROUND(c_investBack+c_investIncome+c_fixedDispose-c_fixedBuy-c_investPay,2) AS c_invNet,
    ROUND(p_investBack+p_investIncome+p_fixedDispose-p_fixedBuy-p_investPay,2) AS p_invNet,
    c_borrowIn AS c_finIn, p_borrowIn AS p_finIn,
    ROUND(c_debtPay+c_dividendPay,2) AS c_finOut,
    ROUND(p_debtPay+p_dividendPay,2) AS p_finOut,
    ROUND(c_borrowIn-c_debtPay-c_dividendPay,2) AS c_finNet,
    ROUND(p_borrowIn-p_debtPay-p_dividendPay,2) AS p_finNet,
    ROUND(c_saleCash+c_taxReturn+c_otherOpIn-c_buyCash-c_salaryCash-c_taxPaid-c_otherOpOut
          +c_investBack+c_investIncome+c_fixedDispose-c_fixedBuy-c_investPay
          +c_borrowIn-c_debtPay-c_dividendPay+c_fx,2) AS c_netAdd,
    ROUND(p_saleCash+p_taxReturn+p_otherOpIn-p_buyCash-p_salaryCash-p_taxPaid-p_otherOpOut
          +p_investBack+p_investIncome+p_fixedDispose-p_fixedBuy-p_investPay
          +p_borrowIn-p_debtPay-p_dividendPay+p_fx,2) AS p_netAdd,
    ROUND(c_beginCash + c_saleCash+c_taxReturn+c_otherOpIn-c_buyCash-c_salaryCash-c_taxPaid-c_otherOpOut
          +c_investBack+c_investIncome+c_fixedDispose-c_fixedBuy-c_investPay
          +c_borrowIn-c_debtPay-c_dividendPay+c_fx,2) AS c_endCash,
    ROUND(p_beginCash + p_saleCash+p_taxReturn+p_otherOpIn-p_buyCash-p_salaryCash-p_taxPaid-p_otherOpOut
          +p_investBack+p_investIncome+p_fixedDispose-p_fixedBuy-p_investPay
          +p_borrowIn-p_debtPay-p_dividendPay+p_fx,2) AS p_endCash
  FROM ({cash_base}) b
"""
cash_lines = [
    (1,'title_op',0,'一、经营活动产生的现金流量',None,None),
    (2,'saleCash',1,'　销售商品、提供劳务收到的现金','c_saleCash','p_saleCash'),
    (3,'taxReturn',1,'　收到的税费返还','c_taxReturn','p_taxReturn'),
    (4,'otherOpIn',1,'　收到其他与经营活动有关的现金','c_otherOpIn','p_otherOpIn'),
    (5,'opIn',2,'　经营活动现金流入小计','c_opIn','p_opIn'),
    (6,'buyCash',1,'　购买商品、接受劳务支付的现金','c_buyCash','p_buyCash'),
    (7,'salaryCash',1,'　支付给职工以及为职工支付的现金','c_salaryCash','p_salaryCash'),
    (8,'taxPaid',1,'　支付的各项税费','c_taxPaid','p_taxPaid'),
    (9,'otherOpOut',1,'　支付其他与经营活动有关的现金','c_otherOpOut','p_otherOpOut'),
    (10,'opOut',2,'　经营活动现金流出小计','c_opOut','p_opOut'),
    (11,'opNet',3,'　经营活动产生的现金流量净额','c_opNet','p_opNet'),
    (12,'title_inv',0,'二、投资活动产生的现金流量',None,None),
    (13,'investBack',1,'　收回投资收到的现金','c_investBack','p_investBack'),
    (14,'investIncome',1,'　取得投资收益收到的现金','c_investIncome','p_investIncome'),
    (15,'fixedDispose',1,'　处置固定资产、无形资产收到的现金净额','c_fixedDispose','p_fixedDispose'),
    (16,'invIn',2,'　投资活动现金流入小计','c_invIn','p_invIn'),
    (17,'fixedBuy',1,'　购建固定资产、无形资产支付的现金','c_fixedBuy','p_fixedBuy'),
    (18,'investPay',1,'　投资支付的现金','c_investPay','p_investPay'),
    (19,'invOut',2,'　投资活动现金流出小计','c_invOut','p_invOut'),
    (20,'invNet',3,'　投资活动产生的现金流量净额','c_invNet','p_invNet'),
    (21,'title_fin',0,'三、筹资活动产生的现金流量',None,None),
    (22,'borrowIn',1,'　取得借款收到的现金','c_borrowIn','p_borrowIn'),
    (23,'finIn',2,'　筹资活动现金流入小计','c_finIn','p_finIn'),
    (24,'debtPay',1,'　偿还债务支付的现金','c_debtPay','p_debtPay'),
    (25,'dividendPay',1,'　分配股利、利润或偿付利息支付的现金','c_dividendPay','p_dividendPay'),
    (26,'finOut',2,'　筹资活动现金流出小计','c_finOut','p_finOut'),
    (27,'finNet',3,'　筹资活动产生的现金流量净额','c_finNet','p_finNet'),
    (28,'fx',1,'四、汇率变动对现金及现金等价物的影响','c_fx','p_fx'),
    (29,'netAdd',3,'五、现金及现金等价物净增加额','c_netAdd','p_netAdd'),
    (30,'beginCash',1,'　加：期初现金及现金等价物余额','c_beginCash','p_beginCash'),
    (31,'endCash',3,'六、期末现金及现金等价物余额','c_endCash','p_endCash'),
]
cur.execute("DROP VIEW IF EXISTS v_report_cash")
cur.execute("CREATE VIEW v_report_cash AS\nWITH calc AS (\n%s\n)\n%s" %
            (cash_calc, union_lines(cash_lines, 'calc')))

# ---------------- 利润表视图 ----------------
income_keys = ['mainIncome','otherIncome','mainCost','otherCost','taxSur','sellExp','manageExp',
               'financeExp','assetLoss','fairValue','investIncome','nonOpIn','nonOpOut','taxRate']
income_base = pivot('wb_report_income', income_keys)
op = 'c_mainIncome+c_otherIncome-c_mainCost-c_otherCost-c_taxSur-c_sellExp-c_manageExp-c_financeExp-c_assetLoss+c_fairValue+c_investIncome'
opp = 'p_mainIncome+p_otherIncome-p_mainCost-p_otherCost-p_taxSur-p_sellExp-p_manageExp-p_financeExp-p_assetLoss+p_fairValue+p_investIncome'
income_calc = f"""
  SELECT b.*,
    ROUND(c_mainIncome+c_otherIncome,2) AS c_income,
    ROUND(p_mainIncome+p_otherIncome,2) AS p_income,
    ROUND(c_mainCost+c_otherCost,2) AS c_cost,
    ROUND(p_mainCost+p_otherCost,2) AS p_cost,
    ROUND({op},2) AS c_opProfit, ROUND({opp},2) AS p_opProfit,
    ROUND({op}+c_nonOpIn-c_nonOpOut,2) AS c_totalProfit,
    ROUND({opp}+p_nonOpIn-p_nonOpOut,2) AS p_totalProfit,
    ROUND(({op}+c_nonOpIn-c_nonOpOut)*c_taxRate,2) AS c_incomeTax,
    ROUND(({opp}+p_nonOpIn-p_nonOpOut)*p_taxRate,2) AS p_incomeTax,
    ROUND(({op}+c_nonOpIn-c_nonOpOut)*(1-c_taxRate),2) AS c_netProfit,
    ROUND(({opp}+p_nonOpIn-p_nonOpOut)*(1-p_taxRate),2) AS p_netProfit
  FROM ({income_base}) b
"""
income_lines = [
    (1,'income',1,'　一、营业收入','c_income','p_income'),
    (2,'mainIncome',1,'　　其中：主营业务收入','c_mainIncome','p_mainIncome'),
    (3,'otherIncome',1,'　　　　　其他业务收入','c_otherIncome','p_otherIncome'),
    (4,'cost',1,'　减：营业成本','c_cost','p_cost'),
    (5,'mainCost',1,'　　其中：主营业务成本','c_mainCost','p_mainCost'),
    (6,'otherCost',1,'　　　　　其他业务成本','c_otherCost','p_otherCost'),
    (7,'taxSur',1,'　　　　税金及附加','c_taxSur','p_taxSur'),
    (8,'sellExp',1,'　　　　销售费用','c_sellExp','p_sellExp'),
    (9,'manageExp',1,'　　　　管理费用','c_manageExp','p_manageExp'),
    (10,'financeExp',1,'　　　　财务费用','c_financeExp','p_financeExp'),
    (11,'assetLoss',1,'　　　　资产减值损失','c_assetLoss','p_assetLoss'),
    (12,'fairValue',1,'　加：公允价值变动收益','c_fairValue','p_fairValue'),
    (13,'investIncome',1,'　　　投资收益','c_investIncome','p_investIncome'),
    (14,'opProfit',3,'　二、营业利润','c_opProfit','p_opProfit'),
    (15,'nonOpIn',1,'　加：营业外收入','c_nonOpIn','p_nonOpIn'),
    (16,'nonOpOut',1,'　减：营业外支出','c_nonOpOut','p_nonOpOut'),
    (17,'totalProfit',3,'　三、利润总额','c_totalProfit','p_totalProfit'),
    (18,'incomeTax',1,'　减：所得税费用','c_incomeTax','p_incomeTax'),
    (19,'netProfit',3,'　四、净利润','c_netProfit','p_netProfit'),
]
cur.execute("DROP VIEW IF EXISTS v_report_income")
cur.execute("CREATE VIEW v_report_income AS\nWITH calc AS (\n%s\n)\n%s" %
            (income_calc, union_lines(income_lines, 'calc')))

# ---------------- 资产负债表视图 ----------------
bal_keys = ['tradeFin','notesRecv','accountsRecv','prepay','otherRecv','stockBase','fixedAsset',
            'intangible','longDeferred','shortLoan','notesPay','accountsPayBase','advance',
            'salaryPay','taxPay','otherPay','longLoan','paidCapital','capitalReserve','surplusReserve']
bal_base = pivot('wb_report_balance', bal_keys)
open_sql = f"(SELECT COALESCE(SUM(init_payable),0) FROM wb_supplier_opening WHERE period='{PERIOD}')"
cash_end = "(SELECT cur FROM v_report_cash WHERE item_key='endCash')"
cash_begin = "(SELECT pre FROM v_report_cash WHERE item_key='endCash')"
bal_calc = f"""
  SELECT b.*, {open_sql} AS open_amt, {cash_end} AS c_cash, {cash_begin} AS p_cash,
    CASE WHEN {open_sql} > 0 THEN {open_sql} ELSE c_accountsPayBase END AS c_accountsPay,
    CASE WHEN {open_sql} > 0 THEN {open_sql} ELSE p_accountsPayBase END AS p_accountsPay,
    ROUND(c_stockBase + CASE WHEN {open_sql} > 0 THEN {open_sql} ELSE 0 END,2) AS c_stock,
    ROUND(p_stockBase + CASE WHEN {open_sql} > 0 THEN {open_sql} ELSE 0 END,2) AS p_stock
  FROM ({bal_base}) b
"""
assets_c = 'c_cash+c_tradeFin+c_notesRecv+c_accountsRecv+c_prepay+c_otherRecv+c_stock'
assets_p = 'p_cash+p_tradeFin+p_notesRecv+p_accountsRecv+p_prepay+p_otherRecv+p_stock'
liabs_c = 'c_shortLoan+c_notesPay+c_accountsPay+c_advance+c_salaryPay+c_taxPay+c_otherPay+c_longLoan'
liabs_p = 'p_shortLoan+p_notesPay+p_accountsPay+p_advance+p_salaryPay+p_taxPay+p_otherPay+p_longLoan'
bal_derive = f"""
  SELECT x.*,
    ROUND({assets_c.replace('+c_stock','')}+c_stock,2) AS c_curAsset,
    ROUND({assets_p.replace('+p_stock','')}+p_stock,2) AS p_curAsset,
    ROUND(c_fixedAsset+c_intangible+c_longDeferred,2) AS c_nonCurAsset,
    ROUND(p_fixedAsset+p_intangible+p_longDeferred,2) AS p_nonCurAsset,
    ROUND({assets_c}+c_fixedAsset+c_intangible+c_longDeferred,2) AS c_totalAsset,
    ROUND({assets_p}+p_fixedAsset+p_intangible+p_longDeferred,2) AS p_totalAsset,
    ROUND({liabs_c.replace('+c_longLoan','')},2) AS c_curLiab,
    ROUND({liabs_p.replace('+p_longLoan','')},2) AS p_curLiab,
    c_longLoan AS c_nonCurLiab, p_longLoan AS p_nonCurLiab,
    ROUND({liabs_c},2) AS c_totalLiab, ROUND({liabs_p},2) AS p_totalLiab,
    ROUND({assets_c}+c_fixedAsset+c_intangible+c_longDeferred-({liabs_c})
          -c_paidCapital-c_capitalReserve-c_surplusReserve,2) AS c_retained,
    ROUND({assets_p}+p_fixedAsset+p_intangible+p_longDeferred-({liabs_p})
          -p_paidCapital-p_capitalReserve-p_surplusReserve,2) AS p_retained
  FROM ({bal_calc}) x
"""
bal_final = f"""
  SELECT y.*,
    ROUND(c_paidCapital+c_capitalReserve+c_surplusReserve+c_retained,2) AS c_totalEquity,
    ROUND(p_paidCapital+p_capitalReserve+p_surplusReserve+p_retained,2) AS p_totalEquity,
    ROUND(c_totalLiab+c_paidCapital+c_capitalReserve+c_surplusReserve+c_retained,2) AS c_totalLE,
    ROUND(p_totalLiab+p_paidCapital+p_capitalReserve+p_surplusReserve+p_retained,2) AS p_totalLE
  FROM ({bal_derive}) y
"""
def bval(v):
    if v is None:
        return 'NULL'
    if isinstance(v, str) and not (v.startswith('c_') or v.startswith('p_')):
        return "'%s'" % v.replace("'", "''")
    return v
bal_lines = [
    (1,0,'资　产','期末余额','年初余额','负债和所有者权益','期末余额','年初余额'),
    (2,0,'流动资产：',None,None,'流动负债：',None,None),
    (3,1,'　货币资金','c_cash','p_cash','　短期借款','c_shortLoan','p_shortLoan'),
    (4,1,'　交易性金融资产','c_tradeFin','p_tradeFin','　应付票据','c_notesPay','p_notesPay'),
    (5,1,'　应收票据','c_notesRecv','p_notesRecv','　应付账款','c_accountsPay','p_accountsPay'),
    (6,1,'　应收账款','c_accountsRecv','p_accountsRecv','　预收款项','c_advance','p_advance'),
    (7,1,'　预付款项','c_prepay','p_prepay','　应付职工薪酬','c_salaryPay','p_salaryPay'),
    (8,1,'　其他应收款','c_otherRecv','p_otherRecv','　应交税费','c_taxPay','p_taxPay'),
    (9,1,'　存货','c_stock','p_stock','　其他应付款','c_otherPay','p_otherPay'),
    (10,2,'　流动资产合计','c_curAsset','p_curAsset','　流动负债合计','c_curLiab','p_curLiab'),
    (11,0,'非流动资产：',None,None,'非流动负债：',None,None),
    (12,1,'　固定资产','c_fixedAsset','p_fixedAsset','　长期借款','c_longLoan','p_longLoan'),
    (13,1,'　无形资产','c_intangible','p_intangible','　非流动负债合计','c_nonCurLiab','p_nonCurLiab'),
    (14,1,'　长期待摊费用','c_longDeferred','p_longDeferred','　负债合计','c_totalLiab','p_totalLiab'),
    (15,2,'　非流动资产合计','c_nonCurAsset','p_nonCurAsset','所有者权益：',None,None),
    (16,0,None,None,None,'　实收资本（或股本）','c_paidCapital','p_paidCapital'),
    (17,0,None,None,None,'　资本公积','c_capitalReserve','p_capitalReserve'),
    (18,0,None,None,None,'　盈余公积','c_surplusReserve','p_surplusReserve'),
    (19,0,None,None,None,'　未分配利润','c_retained','p_retained'),
    (20,0,None,None,None,'　所有者权益合计','c_totalEquity','p_totalEquity'),
    (21,3,'资产总计','c_totalAsset','p_totalAsset','负债和所有者权益总计','c_totalLE','p_totalLE'),
]
bal_parts = []
for i,(seq,level,aL,aE,aB,lL,lE,lB) in enumerate(bal_lines):
    key = f'row{seq}'
    bal_parts.append(
        f"SELECT {seq} AS seq, '{key}' AS item_key, {level} AS level, "
        f"{bval(aL)} AS aLabel, {bval(aE)} AS aEnd, {bval(aB)} AS aBegin, "
        f"{bval(lL)} AS lLabel, {bval(lE)} AS lEnd, {bval(lB)} AS lBegin FROM calc")
bal_union = "\nUNION ALL\n".join(bal_parts)
cur.execute("DROP VIEW IF EXISTS v_report_balance")
cur.execute("CREATE VIEW v_report_balance AS\nWITH calc AS (\n%s\n)\n%s" % (bal_final, bal_union))

conn.commit()
print('视图已建立: v_report_cash, v_report_income, v_report_balance')

# ---------------- 校验 ----------------
cur.execute("SELECT aEnd,lEnd,aBegin,lBegin FROM v_report_balance WHERE seq=21")
b21 = cur.fetchone()
cur.execute("SELECT cur FROM v_report_cash WHERE item_key='endCash'")
cash_end_v = cur.fetchone()[0]
cur.execute("SELECT cur FROM v_report_cash WHERE item_key='beginCash'")
cash_begin_v = cur.fetchone()[0]
cur.execute("SELECT cur FROM v_report_cash WHERE item_key='netAdd'")
netadd_v = cur.fetchone()[0]
cur.execute("SELECT cur FROM v_report_income WHERE item_key='netProfit'")
netprofit_v = cur.fetchone()[0]
cur.execute("SELECT cur FROM v_report_income WHERE item_key='totalProfit'")
totalprofit_v = cur.fetchone()[0]
cur.execute("SELECT cur FROM v_report_income WHERE item_key='incomeTax'")
incometax_v = cur.fetchone()[0]
cur.execute("SELECT lEnd FROM v_report_balance WHERE lLabel='　应付账款'")
payable_v = cur.fetchone()[0]
cur.execute("SELECT aEnd FROM v_report_balance WHERE aLabel='　货币资金'")
cash_bs_v = cur.fetchone()[0]
cur.execute("SELECT aEnd FROM v_report_balance WHERE aLabel='　存货'")
stock_bs_v = cur.fetchone()[0]

def f(x): return float(x or 0)
print('\n== 视图数据勾稽校验 ==')
checks = [
    ('期末 资产总计=负债权益总计', f(b21[0])-f(b21[1])),
    ('年初 资产总计=负债权益总计', f(b21[2])-f(b21[3])),
    ('现金流量表 期末=期初+净增加额', f(cash_end_v)-f(cash_begin_v)-f(netadd_v)),
    ('利润表 净利润=利润总额-所得税', f(netprofit_v)-f(totalprofit_v)+f(incometax_v)),
    ('跨表 货币资金(资产表)=现金流量表期末', f(cash_bs_v)-f(cash_end_v)),
]
for name, diff in checks:
    print('  %-38s diff=%.2f %s' % (name, diff, 'OK' if abs(diff) < 0.01 else 'FAIL'))
print('\n应付账款(视图联动) = %s  (供应商开账期初应=23200)' % payable_v)
print('存货(视图联动)= %s  (基础2480000 + 23200 = 2503200)' % stock_bs_v)
print('货币资金(视图) = %s' % cash_end_v)
conn.close()
