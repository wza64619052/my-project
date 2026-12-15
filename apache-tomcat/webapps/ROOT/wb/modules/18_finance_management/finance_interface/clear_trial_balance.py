# -*- coding: utf-8 -*-
"""试算平衡表"先不要数据"：保留科目结构，把期初/发生余额全部归零。

供应商期初由试算平衡表上的"同步供应商期初"按钮从 wb_supplier_opening 灌入。
本脚本幂等，可重复执行。
"""
import pymysql


def main():
    conn = pymysql.connect(host="localhost", user="root", password="root",
                           database="webbuilder", charset="utf8mb4")
    try:
        with conn.cursor() as cur:
            cur.execute("""update wb_account_subject
                           set begin_debit=0, begin_credit=0,
                               period_debit=0, period_credit=0, update_time=now()""")
            cleared = cur.rowcount
            # 清掉旧的结账标记，回到未结账状态
            cur.execute("delete from wb_period_close")
            conn.commit()
            cur.execute("""select sum(begin_debit), sum(begin_credit),
                                  sum(period_debit), sum(period_credit)
                           from wb_account_subject""")
            print("cleared rows:", cleared, "balance sums:", cur.fetchone())
    finally:
        conn.close()


if __name__ == "__main__":
    main()
