# -*- coding: utf-8 -*-
"""
会计科目表：为一级科目补充二级明细科目（金蝶/用友标准）。
- 幂等：已存在的二级科目编码会跳过，不会重复插入。
- 借贷平衡：二级科目期初余额一律为 0，一级原余额保持不变，
  因此全表 begin_debit / begin_credit 合计不变（仍各 11,384,000）。
- 结构：二级 parent_code = 一级编码；一级 is_leaf 置 0。
数据库: MySQL webbuilder / root / root
"""
import pymysql

# 一级科目编码 -> [(二级编码, 二级名称), ...]
CHILDREN = {
    '1001': [('100101', '人民币'), ('100102', '外币')],
    '1002': [('100201', '工商银行'), ('100202', '建设银行'), ('100203', '中国银行')],
    '1012': [('101201', '外埠存款'), ('101202', '银行汇票存款'), ('101203', '信用卡存款')],
    '1101': [('110101', '股票投资'), ('110102', '债券投资'), ('110103', '基金投资')],
    '1121': [('112101', '银行承兑汇票'), ('112102', '商业承兑汇票')],
    '1122': [('112201', '华东区'), ('112202', '华南区'), ('112203', '华北区')],
    '1123': [('112301', '预付货款'), ('112302', '预付费用')],
    '1221': [('122101', '备用金'), ('122102', '押金'), ('122103', '其他应收')],
    '1405': [('140501', '产成品'), ('140502', '半成品'), ('140503', '外购商品')],
    '1601': [('160101', '房屋建筑物'), ('160102', '机器设备'), ('160103', '运输工具'), ('160104', '电子设备')],
    '1602': [('160201', '房屋建筑物折旧'), ('160202', '机器设备折旧')],
    '1701': [('170101', '土地使用权'), ('170102', '专利权'), ('170103', '软件')],
    '1801': [('180101', '装修费'), ('180102', '租金')],
    '2001': [('200101', '银行借款'), ('200102', '其他借款')],
    '2201': [('220101', '银行承兑汇票'), ('220102', '商业承兑汇票')],
    '2202': [('220201', '华东供应商'), ('220202', '华南供应商')],
    '2203': [('220301', '预收货款'), ('220302', '预收定金')],
    '2211': [('221101', '工资'), ('221102', '社会保险费'), ('221103', '住房公积金'), ('221104', '职工福利费')],
    '2221': [('222101', '应交增值税'), ('222102', '应交所得税'), ('222103', '应交城建税'), ('222104', '应交教育费附加')],
    '2241': [('224101', '存入保证金'), ('224102', '其他应付')],
    '2501': [('250101', '银行长期借款'), ('250102', '其他长期借款')],
    '4001': [('400101', '国家资本'), ('400102', '法人资本'), ('400103', '个人资本')],
    '4002': [('400201', '资本溢价'), ('400202', '其他资本公积')],
    '4101': [('410101', '法定盈余公积'), ('410102', '任意盈余公积')],
    '4103': [('410301', '本年利润结转')],
    '4104': [('410401', '未分配利润'), ('410402', '提取盈余公积'), ('410403', '应付股利')],
    '5001': [('500101', '基本生产成本'), ('500102', '辅助生产成本')],
    '6001': [('600101', '主营业务收入-产品'), ('600102', '主营业务收入-服务')],
    '6051': [('605101', '材料销售收入'), ('605102', '出租收入')],
    '6401': [('640101', '主营业务成本-产品'), ('640102', '主营业务成本-服务')],
    '6402': [('640201', '其他业务成本-材料'), ('640202', '其他业务成本-出租')],
    '6403': [('640301', '消费税'), ('640302', '城建税'), ('640303', '教育费附加')],
    '6601': [('660101', '职工薪酬'), ('660102', '广告费'), ('660103', '运输费'), ('660104', '业务招待费')],
    '6602': [('660201', '职工薪酬'), ('660202', '办公费'), ('660203', '差旅费'), ('660204', '业务招待费')],
    '6603': [('660301', '利息支出'), ('660302', '利息收入'), ('660303', '手续费')],
    '6701': [('670101', '坏账损失'), ('670102', '存货跌价损失')],
    '6711': [('671101', '非流动资产处置损失'), ('671102', '捐赠支出'), ('671103', '罚款支出')],
    '6801': [('680101', '当期所得税费用'), ('680102', '递延所得税费用')],
}

def main():
    conn = pymysql.connect(host='127.0.0.1', user='root', password='root',
                           database='webbuilder', charset='utf8mb4')
    cur = conn.cursor()
    # 借贷合计（插入前）
    cur.execute("select coalesce(sum(begin_debit),0), coalesce(sum(begin_credit),0) from wb_account_subject")
    before = cur.fetchone()

    inserted = 0
    skipped = 0
    for parent, kids in CHILDREN.items():
        cur.execute("select subject_type, balance_dir, status from wb_account_subject where subject_code=%s", (parent,))
        row = cur.fetchone()
        if not row:
            print("WARN parent not found:", parent)
            continue
        stype, bdir, status = row
        # 一级置为非末级
        cur.execute("update wb_account_subject set is_leaf='0' where subject_code=%s", (parent,))
        for code, name in kids:
            cur.execute("select 1 from wb_account_subject where subject_code=%s", (code,))
            if cur.fetchone():
                skipped += 1
                continue
            sid = pymysql.converters.escape_uuid4() if hasattr(pymysql.converters, 'escape_uuid4') else __import__('uuid').uuid4().hex
            cur.execute(
                "insert into wb_account_subject (sid,subject_code,subject_name,subject_type,balance_dir,parent_code,is_leaf,begin_debit,begin_credit,status,remark) "
                "values (%s,%s,%s,%s,%s,%s,'1',0.00,0.00,%s,%s)",
                (sid, code, name, stype, bdir, parent, status, '二级明细')
            )
            inserted += 1
    conn.commit()

    # 借贷合计（插入后）
    cur.execute("select coalesce(sum(begin_debit),0), coalesce(sum(begin_credit),0) from wb_account_subject")
    after = cur.fetchone()
    cur.execute("select count(*) from wb_account_subject")
    total = cur.fetchone()[0]
    print("inserted:", inserted, "skipped:", skipped, "total rows:", total)
    print("balance before:", before, " after:", after, " unchanged:", before == after)
    conn.close()

if __name__ == '__main__':
    main()
