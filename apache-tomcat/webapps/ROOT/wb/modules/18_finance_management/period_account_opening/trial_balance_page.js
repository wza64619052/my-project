/**
 * 试算平衡表（金蝶 / 用友口径）
 *  - 余额只记末级科目，上级科目由下级汇总得出（只读）
 *  - 三栏式：期初 / 本期发生 / 期末，各分借贷
 *  - 三组等式：期初借=期初贷、本期借=本期贷、期末借=期末贷
 *  - 结账需三组全平；结账后锁定编辑，反结转恢复；反结转留审计日志
 */
(function (root) {
  'use strict';
  var Wb = root.Wb;
  if (!Wb) return;

  var TYPES = ['资产', '负债', '共同', '所有者权益', '成本', '损益'];
  var EDIT_FIELDS = { begin_debit: 1, begin_credit: 1, period_debit: 1, period_credit: 1 };
  var SUM_FIELDS = ['begin_debit','begin_credit','period_debit','period_credit','end_debit','end_credit'];

  function r2(n) { return Math.round(n * 100) / 100; }
  function num(x) { var n = Number(x); return isFinite(n) ? n : 0; }
  function fmt(n) {
    if (n === null || n === undefined) return '';
    var v = r2(num(n));
    if (!v) return '';
    var neg = v < 0;
    var s = Math.abs(v).toFixed(2).replace(/\B(?=(\d{3})+(?!\d))/g, ',');
    return (neg ? '-' : '') + s;
  }

  function ensureStyle() {
    if (root.__wbTbStyle2) return;
    root.__wbTbStyle2 = true;
    Wb.injectStyle('wb-trial-balance-style2', [
      '.tb-group td { font-weight: 500; background: rgba(64,128,200,0.08); }',
      '.tb-parent td { color: #6b7280; background: rgba(128,128,128,0.04); }',
      '.tb-edited td { background: rgba(245,158,11,0.10); }',
      '.tb-subtotal td { font-weight: 500; background: rgba(128,128,128,0.06); }',
      '.tb-total td { font-weight: 500; background: rgba(64,128,200,0.14); }',
      '.tb-ok td { color: #1a7f37; }',
      '.tb-bad td { color: #c0392b; }',
      '.tb-warn td { color: #b45309; }',
      '.tb-stamp-layer { position: absolute; inset: 0; z-index: 30; pointer-events: none; display: flex; flex-direction: column; align-items: center; justify-content: center; overflow: hidden; }',
      '.tb-stamp { display: none; color: #c0392b; border: 0.14em solid #c0392b; border-radius: 0.12em;',
      '  padding: 0.12em 0.42em 0.2em; font-size: 60px; font-weight: 900; letter-spacing: 0.12em;',
      '  line-height: 1; white-space: nowrap; opacity: 0.82; transform: rotate(-16deg);',
      '  text-shadow: 0 0 2px rgba(192,57,43,0.5); box-shadow: inset 0 0 0 0.04em rgba(192,57,43,0.35), 0 0 0 0.04em rgba(192,57,43,0.25);',
      '  font-family: "KaiTi", "STKaiti", "SimSun", serif; }',
      '.tb-stamp.on { display: inline-block; animation: tb-stamp-in 0.45s cubic-bezier(0.2, 1.4, 0.4, 1) both; }',
      '.tb-stamp-sub { display: none; margin-top: 0.6em; font-size: 12px; font-weight: 500; letter-spacing: 0.1em; color: #c0392b; opacity: 0.92; background: rgba(255,255,255,0.72); padding: 2px 8px; border-radius: 3px; white-space: nowrap; }',
      '.tb-stamp-sub.on { display: block; }',
      '@keyframes tb-stamp-in { 0% { opacity: 0; transform: rotate(-16deg) scale(2.6); }',
      '  60% { opacity: 0.9; transform: rotate(-16deg) scale(0.94); }',
      '  100% { opacity: 0.82; transform: rotate(-16deg) scale(1); } }'
    ].join('\n'));
  }

  function install(app, xpath) {
    ensureStyle();
    Wb.apply(app, {
      reload: function () { loadData(); },
      beforeEdit: function (row, column) { return beforeEdit(row, column); },
      onCellEdit: function (value, row, column) { onCellEdit(value, row, column); },
      syncSupplierOpening: function () { doSyncSupplierOpening(); },
      saveBalances: function () { saveBalances(); },
      closePeriod: function () { doClose(); },
      unclosePeriod: function () { doUnclose(); }
    });

    /** 同步供应商开账期初：先确认会覆盖现有试算数据，再调服务端同步 */
    function doSyncSupplierOpening() {
      if (app._tbClosed) { Wb.error('本期已结转，请先反结转再同步'); return; }
      Wb.confirm('同步供应商开账期初：将清空当前试算平衡表数据，按供应商开账重建应付账款期初（借方配平到库存商品）。确认同步？', function () {
        Wb.ajax({
          url: xpath + '/actions&xaction=syncSupplierOpening', json: true,
          success: function (resp) {
            if (resp && resp.ok === false) { Wb.error(resp.msg || '同步失败'); return; }
            Wb.tipDone((resp && resp.msg) || '供应商期初已同步');
            // 通知三大报表自动同步（资产负债表应付账款/存货联动）
            if (Wb.dataVer && Wb.dataVer.set) Wb.dataVer.set('wb_opening_supplier_ver', String(Date.now()));
            loadData();
          }
        });
      });
    }

    function loadData() {
      Wb.ajax({
        url: xpath + '/actions&xaction=select', json: true,
        success: function (resp) {
          var rows = Array.isArray(resp) ? resp : ((resp && (resp.items || resp.rows)) || []);
          app._tbNodes = rows.map(function (r) {
            return {
              subject_code: r.subject_code, subject_name: r.subject_name,
              subject_type: r.subject_type || '其他', balance_dir: r.balance_dir || '借',
              parent_code: r.parent_code || '', is_leaf: String(r.is_leaf) === '1',
              begin_debit: num(r.begin_debit), begin_credit: num(r.begin_credit),
              period_debit: num(r.period_debit), period_credit: num(r.period_credit),
              end_debit: 0, end_credit: 0, _dirty: false
            };
          });
          app._tbByCode = {};
          app._tbNodes.forEach(function (n) { app._tbByCode[n.subject_code] = n; });
          recalc();
          loadStatus();
        }
      });
    }

    function loadStatus() {
      Wb.ajax({
        url: xpath + '/actions&xaction=status', json: true,
        success: function (resp) { applyStamp(!!(resp && resp.closed), resp && resp.closeTime, false); }
      });
    }

    /** 期末推导 + 上级汇总（上级各行都由下级求和，只读） */
    function recalc() {
      var by = app._tbByCode || {};
      // 1) 每个科目算期末
      app._tbNodes.forEach(function (n) {
        var d = String(n.balance_dir) === '贷' ? '贷' : '借';
        var end = (d === '贷')
          ? (n.begin_credit + n.period_credit - n.period_debit)
          : (n.begin_debit + n.period_debit - n.period_credit);
        // 方向正确落正向，异常落反向（供方向校验提示）
        n.end_debit = (d === '借' && end >= 0) || (d === '贷' && end < 0) ? r2(Math.abs(end)) : 0;
        n.end_credit = (d === '贷' && end >= 0) || (d === '借' && end < 0) ? r2(Math.abs(end)) : 0;
      });
      // 2) 清上级
      app._tbNodes.forEach(function (n) {
        if (!n.is_leaf) SUM_FIELDS.forEach(function (f) { n[f] = 0; });
      });
      // 3) 末级向上汇总（编码长的先算）
      app._tbNodes.slice().sort(function (a, b) { return b.subject_code.length - a.subject_code.length; })
        .forEach(function (n) {
          var p = n.parent_code && by[n.parent_code];
          if (!p) return;
          SUM_FIELDS.forEach(function (f) { p[f] = r2(p[f] + n[f]); });
        });
      render();
    }

    function totalsOf(list) {
      var t = {}; SUM_FIELDS.forEach(function (f) { t[f] = 0; });
      list.forEach(function (n) { SUM_FIELDS.forEach(function (f) { t[f] = r2(t[f] + n[f]); }); });
      return t;
    }

    function makeRow(cls, name, src) {
      src = src || {};
      var row = { _cls: cls, code: src.subject_code || '', name: name };
      row.begin_debit = fmt(src.begin_debit); row.begin_credit = fmt(src.begin_credit);
      row.period_debit = fmt(src.period_debit); row.period_credit = fmt(src.period_credit);
      row.end_debit = fmt(src.end_debit); row.end_credit = fmt(src.end_credit);
      return row;
    }

    function render() {
      var nodes = app._tbNodes || [];
      var leaves = nodes.filter(function (n) { return n.is_leaf; });
      var grand = totalsOf(leaves);
      var view = [];

      var types = TYPES.concat(nodes.map(function (n) { return n.subject_type; })
        .filter(function (t) { return TYPES.indexOf(t) < 0; }))
        .filter(function (t, i, arr) { return arr.indexOf(t) === i; });

      types.forEach(function (t) {
        var gl = leaves.filter(function (n) { return n.subject_type === t; });
        if (!gl.length) return;
        view.push(makeRow('tb-group', t + '类', {}));
        gl.forEach(function (n) {
          var nm = n.parent_code ? ('　└ ' + n.subject_name) : n.subject_name;
          view.push(makeRow('tb-leaf' + (n._dirty ? ' tb-edited' : ''), nm, n));
        });
        var sub = totalsOf(gl);
        view.push(makeRow('tb-subtotal', t + '类小计', sub));
      });

      view.push(makeRow('tb-total', '合　计', grand));

      var checks = [
        { name: '期初', d: grand.begin_debit, c: grand.begin_credit },
        { name: '本期发生', d: grand.period_debit, c: grand.period_credit },
        { name: '期末', d: grand.end_debit, c: grand.end_credit }
      ];
      var allBalanced = true;
      checks.forEach(function (g) {
        var diff = r2(g.d - g.c), ok = Math.abs(diff) < 0.005;
        if (!ok) allBalanced = false;
        view.push(makeRow('tb-check ' + (ok ? 'tb-ok' : 'tb-bad'),
          g.name + '试算：' + (ok ? '借贷平衡' : '借贷不平（差额 ' + fmt(diff) + '）'), {}));
      });
      var warn = leaves.filter(function (n) {
        return (String(n.balance_dir) === '借' && n.end_credit > 0) ||
               (String(n.balance_dir) === '贷' && n.end_debit > 0);
      });
      if (warn.length) view.push(makeRow('tb-check tb-warn', '方向异常：' + warn.length + ' 个末级科目余额出现在反方向', {}));

      if (app.grid1 && app.grid1.setData) app.grid1.setData(view);
      app._tbBalanced = allBalanced;
      refreshButtons();
    }

    function beforeEdit(row, column) {
      if (!row || !row.data || app._tbClosed) return false;
      var f = column && column.fieldName;
      if (!EDIT_FIELDS[f]) return false;
      var n = app._tbByCode && app._tbByCode[row.data.code];
      return !!(n && n.is_leaf);
    }

    function onCellEdit(value, row, column) {
      var f = column && column.fieldName;
      var n = row && row.data && app._tbByCode && app._tbByCode[row.data.code];
      if (!EDIT_FIELDS[f] || !n || !n.is_leaf) return;
      n[f] = r2(num(value));
      n._dirty = true;
      recalc();
      if (app.saveBtn) { app.saveBtn.disabled = false; app.saveBtn.text = '保存期初*'; }
    }

    function saveBalances() {
      if (app._tbClosed) { Wb.error('本期已结转，不能修改'); return; }
      var dirty = (app._tbNodes || []).filter(function (n) { return n.is_leaf && n._dirty; });
      if (!dirty.length) { Wb.tipDone('没有需要保存的修改'); return; }
      for (var i = 0; i < dirty.length; i++) {
        var n = dirty[i];
        if (n.begin_debit > 0 && n.begin_credit > 0) { Wb.error(n.subject_code + ' 期初借贷不能同时填列'); return; }
        if (n.period_debit > 0 && n.period_credit > 0) { Wb.error(n.subject_code + ' 本期发生借贷不能同时填列'); return; }
        if (String(n.balance_dir) === '借' && n.begin_credit > 0) { Wb.error(n.subject_code + ' 余额方向应为借方'); return; }
        if (String(n.balance_dir) === '贷' && n.begin_debit > 0) { Wb.error(n.subject_code + ' 余额方向应为贷方'); return; }
      }
      var payload = dirty.map(function (n) {
        return { subject_code: n.subject_code, begin_debit: n.begin_debit, begin_credit: n.begin_credit,
                 period_debit: n.period_debit, period_credit: n.period_credit };
      });
      Wb.ajax({
        url: xpath + '/actions&xaction=saveBalances', json: true,
        params: { rows: JSON.stringify(payload) },
        success: function (resp) {
          if (resp && resp.ok === false) { Wb.error(resp.msg || '保存失败'); return; }
          Wb.tipDone((resp && resp.msg) || '期初数据已保存');
          dirty.forEach(function (n) { n._dirty = false; });
          if (app.saveBtn) { app.saveBtn.disabled = true; app.saveBtn.text = '保存期初'; }
          render();
        }
      });
    }

    function refreshButtons() {
      var closed = !!app._tbClosed, balanced = !!app._tbBalanced;
      if (app.closeBtn) {
        app.closeBtn.disabled = closed || !balanced;
        app.closeBtn.text = closed ? '已结转' : (balanced ? '期初结账' : '三组等式未平，禁止结账');
      }
      if (app.uncloseBtn) {
        app.uncloseBtn.disabled = !closed;
        app.uncloseBtn.text = closed ? '反结转' : '未结转';
      }
    }

    function applyStamp(closed, closeTime, animate) {
      app._tbClosed = !!closed;
      refreshButtons();
      var layer = stampLayer();
      if (!layer) return;
      var stamp = layer.querySelector('.tb-stamp'), sub = layer.querySelector('.tb-stamp-sub');
      if (closed) {
        if (sub) { sub.textContent = closeTime ? ('结账时间 ' + closeTime) : ''; sub.classList.add('on'); }
        if (stamp) {
          stamp.classList.remove('on');
          if (animate) void stamp.offsetWidth;
          stamp.classList.add('on');
        }
      } else {
        if (stamp) stamp.classList.remove('on');
        if (sub) { sub.classList.remove('on'); sub.textContent = ''; }
      }
    }

    function stampLayer() {
      if (app._tbStampLayer && app._tbStampLayer.isConnected) return app._tbStampLayer;
      var host = (app.grid1 && app.grid1.el) || (app.viewport1 && app.viewport1.el);
      if (!host) return null;
      var pos = root.getComputedStyle ? root.getComputedStyle(host).position : '';
      if (!pos || pos === 'static') host.style.position = 'relative';
      var box = document.createElement('div'); box.className = 'tb-stamp-layer';
      var stamp = document.createElement('div'); stamp.className = 'tb-stamp'; stamp.textContent = '已结转';
      var sub = document.createElement('div'); sub.className = 'tb-stamp-sub';
      box.appendChild(stamp); box.appendChild(sub); host.appendChild(box);
      app._tbStampLayer = box;
      return box;
    }

    function doClose() {
      if (app._tbClosed) { Wb.error('本期已结转，如需调整请先反结转'); return; }
      if (!app._tbBalanced) { Wb.error('三组等式未全部平衡，不能结账'); return; }
      var dirty = (app._tbNodes || []).filter(function (n) { return n._dirty; });
      if (dirty.length) { Wb.error('有 ' + dirty.length + ' 个未保存的修改，请先保存期初'); return; }
      Wb.confirm('三组等式（期初 / 本期发生 / 期末）均已平衡，确认期初结账并锁定本期数据？', function () {
        Wb.ajax({
          url: xpath + '/actions&xaction=closePeriod', json: true,
          success: function (resp) {
            if (resp && resp.ok === false) { Wb.error(resp.msg || '结账失败'); return; }
            Wb.tipDone((resp && resp.msg) || '期初结账成功');
            applyStamp(true, null, true);
            loadStatus();
          }
        });
      });
    }

    function doUnclose() {
      if (!app._tbClosed) { Wb.error('本期未结转，无需反结转'); return; }
      Wb.confirm('确认反结转？将撤销结账标记、恢复期初可编辑，操作会记入审计日志。', function () {
        Wb.ajax({
          url: xpath + '/actions&xaction=unclosePeriod', json: true,
          success: function (resp) {
            if (resp && resp.ok === false) { Wb.error(resp.msg || '反结转失败'); return; }
            Wb.tipDone((resp && resp.msg) || '反结转成功');
            applyStamp(false, null, false);
          }
        });
      });
    }

    Wb.whenReady(function () { return !!(app && app.grid1 && app.grid1.setData); }, loadData);
  }

  Wb.apply(Wb, { TrialBalance: { install: install, fmt: fmt } });
})(typeof window !== 'undefined' ? window : this);
