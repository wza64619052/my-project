/**
 * 财务报表页面公共渲染逻辑（资产负债表 / 利润表 / 现金流量表共用）
 *
 * 用法：页面 initialize 里
 *   Wb.load('@xpath/../finance_reports/report_page.js', function () {
 *     Wb.ReportPage.init(app, xpath, 'balance');
 *   });
 * 其中第三个参数为 'balance' / 'income' / 'cash'。
 *
 * 职责：
 *  - 等 grid 就绪后从 MySQL 视图（report_data.xwl）读取报表数据并 setData
 *  - 数据来源：v_report_balance / v_report_income / v_report_cash
 *    合计、小计、净利润、未分配利润倒挤、供应商期初联动全部由视图 SQL 完成
 *  - 金额统一格式化为千分位两位小数；合计/总计行整行加粗并加底色
 *  - 期间标签写入工具栏
 */
(function (root) {
  'use strict';
  var Wb = root.Wb;
  if (!Wb) return;

  var moneyFmt = null;
  function fmt(n) {
    if (n === null || n === undefined) return '';
    var neg = n < 0;
    var s = Math.abs(n).toFixed(2).replace(/\B(?=(\d{3})+(?!\d))/g, ',');
    return (neg ? '-' : '') + s;
  }

  function clsFor(level, label) {
    // level 3=总计/合计，2=小计 → 加粗
    if (level === 3) return 'wb-rpt-total';
    if (level === 2) return 'wb-rpt-subtotal';
    if (level === 0 && label && (label.indexOf('营业收入') >= 0 || label.indexOf('营业利润') >= 0)) return 'wb-rpt-total';
    return '';
  }

  // 框架 sys.db.lowercase=true 会把驼峰列名转成小写：aLabel -> alabel。
  // 这里大小写都兼容，避免视图列名为驼峰时取到 undefined 导致空表。
  function pick(r, name) {
    if (r == null) return undefined;
    var v = r[name];
    if (v !== undefined) return v;
    return r[name.charAt(0).toLowerCase() + name.substring(1)];
  }

  // 资产负债表：左右两栏，一个 grid 六列
  function fillBalance(rows) {
    return rows.map(function (r) {
      var level = pick(r, 'level');
      var aL = pick(r, 'aLabel'), lL = pick(r, 'lLabel');
      var c = clsFor(level, aL) || clsFor(level, lL);
      return {
        _cls: c,
        aLabel: aL, aEnd: fmt(pick(r, 'aEnd')), aBegin: fmt(pick(r, 'aBegin')),
        lLabel: lL, lEnd: fmt(pick(r, 'lEnd')), lBegin: fmt(pick(r, 'lBegin'))
      };
    });
  }

  // 利润表 / 现金流量表：单栏，项目 + 本期 + 上期
  function fillSingle(rows) {
    return rows.map(function (r) {
      return {
        _cls: clsFor(r.level, r.label),
        label: r.label, cur: fmt(r.cur), pre: fmt(r.pre)
      };
    });
  }

  function ensureStyle() {
    if (root.__wbRptStyle) return;
    root.__wbRptStyle = true;
    Wb.injectStyle('wb-report-style', [
      '.wb-rpt-subtotal td { font-weight: 600; background: rgba(128,128,128,0.06); }',
      '.wb-rpt-total td { font-weight: 700; background: rgba(64,128,200,0.10); }',
      '.wb-report-grid .w-grid-cell.num, .wb-report-grid .w-grid-cell.number { text-align: right; }'
    ].join('\n'));
  }

  var DATA_URL = 'm?xwl=18_finance_management/financial_reports/report_data&xaction=select&report=';
  var VER_KEY = 'wb_opening_supplier_ver';

  // 直接从 MySQL 视图读取报表：数据只有库表一份，合计/勾稽/期初联动全部在视图里算好
  function load(app, name) {
    Wb.whenReady(function () { return !!(app && app.grid1 && app.grid1.setData); }, function () {
      Wb.ajax({
        url: DATA_URL + encodeURIComponent(name), json: true,
        success: function (resp) {
          if (!resp || resp.ok !== true || !resp.rows) {
            if (app.grid1.setData) app.grid1.setData([]);
            return;
          }
          var viewRows = name === 'balance' ? fillBalance(resp.rows) : fillSingle(resp.rows);
          app.grid1.setData(viewRows);
          if (app.periodLabel && app.periodLabel.setValue) app.periodLabel.setValue('2026 年 11 期');
        },
        failure: function () { if (app.grid1.setData) app.grid1.setData([]); }
      });
    });
  }

  function init(app, xpath, name) {
    ensureStyle();
    // 刷新按钮：重新拉源头数据
    Wb.apply(app, { reload: function () { load(app, name); } });
    if (app.grid1 && app.grid1.el && app.grid1.el.classList) app.grid1.el.classList.add('wb-report-grid');
    load(app, name);
    // 供应商期初/试算平衡同步后会自动刷新报表，无需手工操作
    if (Wb.dataVer && Wb.dataVer.watch) {
      Wb.dataVer.watch(VER_KEY, function () { load(app, name); }, 2500);
    }
  }

  Wb.apply(Wb, { ReportPage: { init: init, fmt: fmt } });
})(typeof window !== 'undefined' ? window : this);
