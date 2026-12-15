/**
 * 三大报表示例数据（金蝶 / 用友标准表样）
 *
 * 设计原则：
 * 1) 只有「明细」是假数据；全部「小计 / 合计 / 净额 / 利润总额 / 净利润」由 calc() 从明细公式算出，不写死。
 * 2) 本期、上期用同一个 calc() 计算，两期各自自洽；上期期末现金 = 本期期初现金。
 * 3) 勾稽闭环：
 *    - 资产负债表：资产总计 === 负债和所有者权益总计（未分配利润倒挤保证平衡，期末/年初均成立）
 *    - 利润表：营业收入→营业利润→利润总额→净利润 逐级计算，所得税 = 利润总额 × 25%
 *    - 现金流量表：现金净增加额 = 经营净额 + 投资净额 + 筹资净额 + 汇率影响；期末 = 期初 + 净增加额
 *    - 跨表：资产负债表「货币资金」期末/年初 = 现金流量表「期末/期初现金余额」
 * 4) 接真实数据时只需替换各 calc 入参里的明细，所有合计自动重算。
 */
(function (root) {
  'use strict';

  // ---------- 工具 ----------
  function r2(n) { return Math.round(n * 100) / 100; }
  function sum() {
    var t = 0;
    for (var i = 0; i < arguments.length; i++) t += arguments[i];
    return r2(t);
  }
  // level: 0=分组标题/表头 1=明细 2=小计 3=合计/总计
  function row(level, label, cur, pre, extra) {
    var o = { level: level, label: label, cur: cur, pre: pre };
    if (extra) for (var k in extra) o[k] = extra[k];
    return o;
  }

  // ========== 现金流量表 ==========
  function calcCash(x) {
    var opIn = sum(x.saleCash, x.taxReturn, x.otherOpIn);
    var opOut = sum(x.buyCash, x.salaryCash, x.taxPaid, x.otherOpOut);
    var opNet = sum(opIn, -opOut);
    var invIn = sum(x.investBack, x.investIncome, x.fixedDispose);
    var invOut = sum(x.fixedBuy, x.investPay);
    var invNet = sum(invIn, -invOut);
    var finIn = sum(x.borrowIn);
    var finOut = sum(x.debtPay, x.dividendPay);
    var finNet = sum(finIn, -finOut);
    var netAdd = sum(opNet, invNet, finNet, x.fx);
    var endCash = sum(x.beginCash, netAdd);
    return {
      saleCash: x.saleCash, taxReturn: x.taxReturn, otherOpIn: x.otherOpIn,
      buyCash: x.buyCash, salaryCash: x.salaryCash, taxPaid: x.taxPaid, otherOpOut: x.otherOpOut,
      investBack: x.investBack, investIncome: x.investIncome, fixedDispose: x.fixedDispose,
      fixedBuy: x.fixedBuy, investPay: x.investPay,
      borrowIn: x.borrowIn, debtPay: x.debtPay, dividendPay: x.dividendPay,
      fx: x.fx, beginCash: x.beginCash,
      opIn: opIn, opOut: opOut, opNet: opNet,
      invIn: invIn, invOut: invOut, invNet: invNet,
      finIn: finIn, finOut: finOut, finNet: finNet,
      netAdd: netAdd, endCash: endCash
    };
  }
  function buildCashFlow() {
    // 本期明细
    var cur = calcCash({
      saleCash: 9200000, taxReturn: 45000, otherOpIn: 88000,
      buyCash: 5600000, salaryCash: 1350000, taxPaid: 480000, otherOpOut: 320000,
      investBack: 200000, investIncome: 68000, fixedDispose: 30000,
      fixedBuy: 520000, investPay: 300000,
      borrowIn: 1500000, debtPay: 900000, dividendPay: 180000,
      fx: 0, beginCash: 820000
    });
    // 上期明细（期末 = 820000 = 本期期初）
    var pre = calcCash({
      saleCash: 8100000, taxReturn: 30000, otherOpIn: 60000,
      buyCash: 5900000, salaryCash: 1200000, taxPaid: 410000, otherOpOut: 280000,
      investBack: 100000, investIncome: 40000, fixedDispose: 12000,
      fixedBuy: 380000, investPay: 200000,
      borrowIn: 1000000, debtPay: 700000, dividendPay: 120000,
      fx: 0, beginCash: 668000
    });

    var rows = [
      row(0, '一、经营活动产生的现金流量', null, null),
      row(1, '　销售商品、提供劳务收到的现金', cur.saleCash, pre.saleCash),
      row(1, '　收到的税费返还', cur.taxReturn, pre.taxReturn),
      row(1, '　收到其他与经营活动有关的现金', cur.otherOpIn, pre.otherOpIn),
      row(2, '　经营活动现金流入小计', cur.opIn, pre.opIn),
      row(1, '　购买商品、接受劳务支付的现金', cur.buyCash, pre.buyCash),
      row(1, '　支付给职工以及为职工支付的现金', cur.salaryCash, pre.salaryCash),
      row(1, '　支付的各项税费', cur.taxPaid, pre.taxPaid),
      row(1, '　支付其他与经营活动有关的现金', cur.otherOpOut, pre.otherOpOut),
      row(2, '　经营活动现金流出小计', cur.opOut, pre.opOut),
      row(3, '　经营活动产生的现金流量净额', cur.opNet, pre.opNet),
      row(0, '二、投资活动产生的现金流量', null, null),
      row(1, '　收回投资收到的现金', cur.investBack, pre.investBack),
      row(1, '　取得投资收益收到的现金', cur.investIncome, pre.investIncome),
      row(1, '　处置固定资产、无形资产收到的现金净额', cur.fixedDispose, pre.fixedDispose),
      row(2, '　投资活动现金流入小计', cur.invIn, pre.invIn),
      row(1, '　购建固定资产、无形资产支付的现金', cur.fixedBuy, pre.fixedBuy),
      row(1, '　投资支付的现金', cur.investPay, pre.investPay),
      row(2, '　投资活动现金流出小计', cur.invOut, pre.invOut),
      row(3, '　投资活动产生的现金流量净额', cur.invNet, pre.invNet),
      row(0, '三、筹资活动产生的现金流量', null, null),
      row(1, '　取得借款收到的现金', cur.borrowIn, pre.borrowIn),
      row(2, '　筹资活动现金流入小计', cur.finIn, pre.finIn),
      row(1, '　偿还债务支付的现金', cur.debtPay, pre.debtPay),
      row(1, '　分配股利、利润或偿付利息支付的现金', cur.dividendPay, pre.dividendPay),
      row(2, '　筹资活动现金流出小计', cur.finOut, pre.finOut),
      row(3, '　筹资活动产生的现金流量净额', cur.finNet, pre.finNet),
      row(1, '四、汇率变动对现金及现金等价物的影响', cur.fx, pre.fx),
      row(3, '五、现金及现金等价物净增加额', cur.netAdd, pre.netAdd),
      row(1, '　加：期初现金及现金等价物余额', cur.beginCash, pre.beginCash),
      row(3, '六、期末现金及现金等价物余额', cur.endCash, pre.endCash)
    ];
    return { type: 'cash', rows: rows, beginCash: cur.beginCash, endCash: cur.endCash, netAdd: cur.netAdd };
  }

  // ========== 利润表 ==========
  function calcIncome(x) {
    var v = {};
    v.income = sum(x.mainIncome, x.otherIncome);
    v.cost = sum(x.mainCost, x.otherCost);
    v.opProfit = sum(v.income, -v.cost, -x.taxSur, -x.sellExp, -x.manageExp,
                     -x.financeExp, -x.assetLoss, x.fairValue, x.investIncome);
    v.totalProfit = sum(v.opProfit, x.nonOpIn, -x.nonOpOut);
    v.incomeTax = r2(v.totalProfit * x.taxRate);
    v.netProfit = sum(v.totalProfit, -v.incomeTax);
    for (var k in x) v[k] = x[k];
    return v;
  }
  function buildIncome() {
    var cur = calcIncome({
      mainIncome: 8600000, otherIncome: 240000,
      mainCost: 5900000, otherCost: 150000,
      taxSur: 96000, sellExp: 420000, manageExp: 580000,
      financeExp: 45000, assetLoss: 30000,
      fairValue: 0, investIncome: 68000,
      nonOpIn: 35000, nonOpOut: 18000, taxRate: 0.25
    });
    var pre = calcIncome({
      mainIncome: 7200000, otherIncome: 180000,
      mainCost: 5000000, otherCost: 120000,
      taxSur: 82000, sellExp: 360000, manageExp: 510000,
      financeExp: 38000, assetLoss: 20000,
      fairValue: 0, investIncome: 52000,
      nonOpIn: 22000, nonOpOut: 12000, taxRate: 0.25
    });
    var rows = [
      row(1, '　一、营业收入', cur.income, pre.income),
      row(1, '　　其中：主营业务收入', cur.mainIncome, pre.mainIncome),
      row(1, '　　　　　其他业务收入', cur.otherIncome, pre.otherIncome),
      row(1, '　减：营业成本', cur.cost, pre.cost),
      row(1, '　　其中：主营业务成本', cur.mainCost, pre.mainCost),
      row(1, '　　　　　其他业务成本', cur.otherCost, pre.otherCost),
      row(1, '　　　　税金及附加', cur.taxSur, pre.taxSur),
      row(1, '　　　　销售费用', cur.sellExp, pre.sellExp),
      row(1, '　　　　管理费用', cur.manageExp, pre.manageExp),
      row(1, '　　　　财务费用', cur.financeExp, pre.financeExp),
      row(1, '　　　　资产减值损失', cur.assetLoss, pre.assetLoss),
      row(1, '　加：公允价值变动收益', cur.fairValue, pre.fairValue),
      row(1, '　　　投资收益', cur.investIncome, pre.investIncome),
      row(3, '　二、营业利润', cur.opProfit, pre.opProfit),
      row(1, '　加：营业外收入', cur.nonOpIn, pre.nonOpIn),
      row(1, '　减：营业外支出', cur.nonOpOut, pre.nonOpOut),
      row(3, '　三、利润总额', cur.totalProfit, pre.totalProfit),
      row(1, '　减：所得税费用', cur.incomeTax, pre.incomeTax),
      row(3, '　四、净利润', cur.netProfit, pre.netProfit)
    ];
    return { type: 'income', rows: rows, netProfit: cur.netProfit, totalProfit: cur.totalProfit };
  }

  // ========== 资产负债表 ==========
  /**
   * @param cash 现金流量表结果（货币资金跨表联动）
   * @param opening 供应商期初数据 { total, suppliers }；传入则覆盖应付账款/存货
   *   - 应付账款 = 供应商开账期初合计（期末=年初，本期无发生）
   *   - 存货 = 原值 + 期初合计（试算平衡表借方配平到"库存商品-外购商品"）
   *   未分配利润由 calc 倒挤，恒等式与跨表勾稽自动保持
   */
  function buildBalance(cash, opening) {
    var payable = (opening && typeof opening.total === 'number') ? r2(opening.total) : 1420000;
    var payableB = payable;
    var stockAdd = (opening && typeof opening.total === 'number') ? r2(opening.total) : 0;
    var d = {
      // 资产明细：货币资金来自现金流量表，跨表联动
      cash: cash.endCash, cashB: cash.beginCash,
      tradeFin: 80000, notesRecv: 210000, accountsRecv: 1860000,
      prepay: 156000, otherRecv: 92000, stock: r2(2480000 + stockAdd),
      fixedAsset: 3650000, intangible: 480000, longDeferred: 75000,
      tradeFinB: 100000, notesRecvB: 180000, accountsRecvB: 1520000,
      prepayB: 130000, otherRecvB: 75000, stockB: r2(2150000 + stockAdd),
      fixedAssetB: 3420000, intangibleB: 500000, longDeferredB: 90000,
      // 负债明细（应付账款来自供应商开账期初）
      shortLoan: 800000, notesPay: 180000, accountsPay: payable, advance: 230000,
      salaryPay: 165000, taxPay: 98000, otherPay: 87600, longLoan: 1200000,
      shortLoanB: 700000, notesPayB: 150000, accountsPayB: payableB, advanceB: 190000,
      salaryPayB: 140000, taxPayB: 82000, otherPayB: 73000, longLoanB: 1000000,
      // 权益固定项
      paidCapital: 2000000, capitalReserve: 500000, surplusReserve: 180000,
      paidCapitalB: 2000000, capitalReserveB: 500000, surplusReserveB: 150000
    };

    function calc(a, e) {
      var curAsset = sum(a.cash, a.tradeFin, a.notesRecv, a.accountsRecv, a.prepay, a.otherRecv, a.stock);
      var nonCurAsset = sum(a.fixedAsset, a.intangible, a.longDeferred);
      var totalAsset = sum(curAsset, nonCurAsset);
      var curLiab = sum(e.shortLoan, e.notesPay, e.accountsPay, e.advance, e.salaryPay, e.taxPay, e.otherPay);
      var nonCurLiab = sum(e.longLoan);
      var totalLiab = sum(curLiab, nonCurLiab);
      // 未分配利润倒挤 → 恒等式成立
      var retained = sum(totalAsset, -totalLiab, -e.paidCapital, -e.capitalReserve, -e.surplusReserve);
      var totalEquity = sum(e.paidCapital, e.capitalReserve, e.surplusReserve, retained);
      var totalLE = sum(totalLiab, totalEquity);
      return {
        curAsset: curAsset, nonCurAsset: nonCurAsset, totalAsset: totalAsset,
        curLiab: curLiab, nonCurLiab: nonCurLiab, totalLiab: totalLiab,
        retained: retained, totalEquity: totalEquity, totalLE: totalLE
      };
    }
    // 期末用 d，年初用同名 B 字段映射成同结构
    var aE = {}, eE = {}, aB = {}, eB = {};
    for (var k in d) {
      if (/B$/.test(k)) { aB[k.slice(0, -1)] = d[k]; eB[k.slice(0, -1)] = d[k]; }
      else { aE[k] = d[k]; eE[k] = d[k]; }
    }
    var C = calc(aE, eE), B = calc(aB, eB);

    function br(level, aLabel, aEnd, aBegin, lLabel, lEnd, lBegin) {
      return { level: level, aLabel: aLabel, aEnd: aEnd, aBegin: aBegin,
               lLabel: lLabel, lEnd: lEnd, lBegin: lBegin };
    }
    var rows = [
      br(0, '资　产', '期末余额', '年初余额', '负债和所有者权益', '期末余额', '年初余额'),
      br(0, '流动资产：', null, null, '流动负债：', null, null),
      br(1, '　货币资金', d.cash, d.cashB, '　短期借款', d.shortLoan, d.shortLoanB),
      br(1, '　交易性金融资产', d.tradeFin, d.tradeFinB, '　应付票据', d.notesPay, d.notesPayB),
      br(1, '　应收票据', d.notesRecv, d.notesRecvB, '　应付账款', d.accountsPay, d.accountsPayB),
      br(1, '　应收账款', d.accountsRecv, d.accountsRecvB, '　预收款项', d.advance, d.advanceB),
      br(1, '　预付款项', d.prepay, d.prepayB, '　应付职工薪酬', d.salaryPay, d.salaryPayB),
      br(1, '　其他应收款', d.otherRecv, d.otherRecvB, '　应交税费', d.taxPay, d.taxPayB),
      br(1, '　存货', d.stock, d.stockB, '　其他应付款', d.otherPay, d.otherPayB),
      br(2, '　流动资产合计', C.curAsset, B.curAsset, '　流动负债合计', C.curLiab, B.curLiab),
      br(0, '非流动资产：', null, null, '非流动负债：', null, null),
      br(1, '　固定资产', d.fixedAsset, d.fixedAssetB, '　长期借款', d.longLoan, d.longLoanB),
      br(1, '　无形资产', d.intangible, d.intangibleB, '　非流动负债合计', C.nonCurLiab, B.nonCurLiab),
      br(1, '　长期待摊费用', d.longDeferred, d.longDeferredB, '　负债合计', C.totalLiab, B.totalLiab),
      br(2, '　非流动资产合计', C.nonCurAsset, B.nonCurAsset, '所有者权益：', null, null),
      br(0, null, null, null, '　实收资本（或股本）', d.paidCapital, d.paidCapitalB),
      br(0, null, null, null, '　资本公积', d.capitalReserve, d.capitalReserveB),
      br(0, null, null, null, '　盈余公积', d.surplusReserve, d.surplusReserveB),
      br(0, null, null, null, '　未分配利润', C.retained, B.retained),
      br(0, null, null, null, '　所有者权益合计', C.totalEquity, B.totalEquity),
      br(3, '资产总计', C.totalAsset, B.totalAsset, '负债和所有者权益总计', C.totalLE, B.totalLE)
    ];
    return {
      type: 'balance', rows: rows,
      totalAsset: C.totalAsset, totalLE: C.totalLE,
      totalAssetB: B.totalAsset, totalLEB: B.totalLE
    };
  }

  // ========== 对外接口 ==========
  var cache = {};
  var opening = null; // 供应商开账期初（由 report_page 从服务端注入）
  var api = {
    get: function (name) {
      if (!cache[name]) {
        if (name === 'cash') cache.cash = buildCashFlow();
        else if (name === 'income') cache.income = buildIncome();
        else if (name === 'balance') cache.balance = buildBalance(api.get('cash'), opening);
      }
      return cache[name];
    },
    /** 注入供应商开账期初并重建资产负债表，实现与试算平衡表联动 */
    setOpening: function (data) {
      opening = data || null;
      cache.balance = null;
      return api.get('balance');
    },
    // 勾稽自检：返回 [{name, diff}]，diff 应为 0
    verify: function () {
      var b = api.get('balance'), i = api.get('income'), c = api.get('cash');
      var cashRows = c.rows;
      var netAddRow = cashRows.filter(function (r) { return r.label.indexOf('净增加额') >= 0; })[0];
      var cashRow = b.rows.filter(function (r) { return r.aLabel && r.aLabel.indexOf('货币资金') >= 0; })[0];
      return [
        { name: '期末 资产总计 = 负债和所有者权益总计', diff: r2(b.totalAsset - b.totalLE) },
        { name: '年初 资产总计 = 负债和所有者权益总计', diff: r2(b.totalAssetB - b.totalLEB) },
        { name: '现金流量表 期末 = 期初 + 净增加额', diff: r2(c.endCash - (c.beginCash + netAddRow.cur)) },
        { name: '现金流量表 上期期末 = 本期期初', diff: r2(cashRows[cashRows.length - 1].pre - c.beginCash) },
        { name: '利润表 净利润 = 利润总额 - 所得税', diff: r2(i.netProfit - (i.totalProfit - i.rows[i.rows.length - 2].cur)) },
        { name: '跨表 资产负债表货币资金期末 = 现金流量表期末余额', diff: r2(cashRow.aEnd - c.endCash) },
        { name: '跨表 资产负债表货币资金年初 = 现金流量表期初余额', diff: r2(cashRow.aBegin - c.beginCash) }
      ];
    }
  };

  if (typeof module !== 'undefined' && module.exports) module.exports = api;
  if (root && root.Wb) root.Wb.FinanceData = api;
  else if (typeof Wb !== 'undefined') Wb.FinanceData = api;
})(typeof window !== 'undefined' ? window : this);
