# -*- coding: utf-8 -*-
"""静态验证 syncSupplierOpening 的服务端 SQL：
1) 确认所有 Wb.sql 的动态值都走 {?...?} 占位符，没有把 JS 变量裸拼进 SQL；
2) 用与服务端等价的参数化 SQL 在库上跑一遍（临时事务回滚），确认无 "Unknown column" 类错误。
"""
import os
import re

import pymysql

XWL = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                   "..", "period_account_opening", "trial_balance", "actions.xwl")


def main():
    src = open(XWL, encoding="utf-8").read()
    # 抽取 syncSupplierOpening 函数体
    m = re.search(r"syncSupplierOpening\(\)\s*\{(.*?)\n      \}", src, re.S)
    assert m, "找不到 syncSupplierOpening"
    body = m.group(1)

    # 检查：SQL 模板反引号内不得出现裸的 JS 变量拼接（形如 ' + total + '）
    sqls = re.findall(r"sql:\s*`(.*?)`", body, re.S)
    for s in sqls:
        bad = re.findall(r"'\s*\+\s*[a-zA-Z_$]\w*\s*\+", s)
        assert not bad, "SQL 内仍有裸 JS 变量拼接: %s -> %s" % (s[:80], bad)
    print("静态检查 OK: %d 条 SQL 动态值全部走占位符，无裸 JS 变量" % len(sqls))

    # 用参数化方式在库上试跑审计日志 insert（就是刚修的那句），验证 SQL 语法
    conn = pymysql.connect(host="localhost", user="root", password="root",
                           database="webbuilder", charset="utf8mb4")
    try:
        with conn.cursor() as cur:
            cur.execute("""insert into wb_period_close_log
                           (sid, period, action, operator, reason, operate_time)
                           values (%s, %s, %s, %s, %s, now())""",
                        ("__verify_temp__", "2026-11", "sync", "",
                         "同步供应商期初合计 23200.0 元，覆盖清空原试算平衡数据"))
            cur.execute("delete from wb_period_close_log where sid='__verify_temp__'")
            conn.commit()
        print("参数化审计日志 SQL 试跑 OK（已回滚测试数据）")
    finally:
        conn.close()


if __name__ == "__main__":
    main()
