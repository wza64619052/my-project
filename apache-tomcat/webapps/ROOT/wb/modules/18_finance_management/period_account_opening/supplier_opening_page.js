/**
 * 供应商期初（期初应付）独立页面逻辑
 * ------------------------------------------------------------------
 * 数据源：wb_supplier_opening（服务端 supplier_opening/actions.xwl）
 * 带入依据：供应商档案 wb_supplier_archive.init_payable
 * 联动：保存/带入后通知版本变化；「同步到试算平衡」调试算平衡表的同步接口
 */
(function (root) {
  'use strict';
  var Wb = root.Wb;
  if (!Wb) return;

  var VER_KEY = 'wb_opening_supplier_ver';
  var SYNC_URL = 'm?xwl=18_finance_management/period_account_opening/trial_balance/actions&xaction=syncSupplierOpening';

  function fmt(n) {
    if (n === null || n === undefined) return '';
    var neg = Number(n) < 0;
    var s = Math.abs(Number(n) || 0).toFixed(2).replace(/\B(?=(\d{3})+(?!\d))/g, ',');
    return (neg ? '-' : '') + s;
  }

  function install(app, xpath) {
    var ACT = 'm?xwl=18_finance_management/period_account_opening/supplier_opening&xaction=';

    function markDirty() {
      if (app.saveBtn) { app.saveBtn.disabled = false; app.saveBtn.text = '保存期初 *'; }
    }

    function render(rows) {
      app._rows = (rows || []).map(function (r) {
        return {
          sid: r.sid, supplier_code: r.supplier_code, supplier_name: r.supplier_name,
          init_payable: fmt(r.init_payable), remark: r.remark || ''
        };
      });
      app.grid1.setData(app._rows);
      var total = 0;
      app._rows.forEach(function (r) { total += Number(String(r.init_payable).replace(/,/g, '')) || 0; });
      if (app.totalLabel) app.totalLabel.text = '期初应付合计：' + fmt(total);
      if (app.saveBtn) { app.saveBtn.disabled = true; app.saveBtn.text = '保存期初'; }
    }

    function load() {
      Wb.ajax({
        url: ACT + 'select', json: true,
        success: function (resp) {
          if (!resp || resp.ok !== true) { Wb.error((resp && resp.msg) || '加载供应商期初失败'); return; }
          render(resp.rows);
        },
        failure: function () { Wb.error('加载供应商期初失败'); }
      });
    }

    // grid 单元格编辑后回写自维护数组（row.data 即 setData 的对象）
    function onCellEdit(value, row, column) {
      var f = column && column.fieldName;
      var data = row && row.data;
      if (!f || !data) return;
      var rec = null;
      (app._rows || []).forEach(function (r) { if (r === data || r.supplier_code === data.supplier_code) rec = r; });
      if (!rec) return;
      if (f === 'init_payable') rec.init_payable = fmt(String(value).replace(/,/g, ''));
      else rec[f] = value;
      if (f === 'init_payable' || f === 'remark' || f === 'supplier_name') markDirty();
      var total = 0;
      app._rows.forEach(function (r) { total += Number(String(r.init_payable).replace(/,/g, '')) || 0; });
      if (app.totalLabel) app.totalLabel.text = '期初应付合计：' + fmt(total);
    }

    function save() {
      var payload = (app._rows || []).map(function (r) {
        return {
          sid: r.sid, supplier_code: r.supplier_code, supplier_name: r.supplier_name,
          init_payable: Number(String(r.init_payable || '0').replace(/,/g, '')),
          remark: r.remark
        };
      });
      Wb.ajax({
        url: ACT + 'save', json: true,
        params: { rows: JSON.stringify(payload) },
        success: function (resp) {
          if (resp && resp.ok === false) { Wb.error(resp.msg || '保存失败'); return; }
          Wb.tipDone((resp && resp.msg) || '供应商期初已保存');
          if (Wb.dataVer && Wb.dataVer.set) Wb.dataVer.set(VER_KEY, String(Date.now()));
          load();
        }
      });
    }

    function importFromArchive() {
      Wb.confirm('从供应商档案带入期初应付？已存在的供应商会跳过，不会覆盖现有数据。', function () {
        Wb.ajax({
          url: ACT + 'importFromArchive', json: true,
          success: function (resp) {
            if (resp && resp.ok === false) { Wb.error(resp.msg || '带入失败'); return; }
            Wb.tipDone((resp && resp.msg) || '已从供应商档案带入');
            if (Wb.dataVer && Wb.dataVer.set) Wb.dataVer.set(VER_KEY, String(Date.now()));
            load();
          }
        });
      });
    }

    function syncToTrial() {
      Wb.confirm('把当前供应商期初同步到试算平衡表？将覆盖试算平衡的期初数据。', function () {
        Wb.ajax({
          url: SYNC_URL, json: true,
          success: function (resp) {
            if (resp && resp.ok === false) { Wb.error(resp.msg || '同步失败'); return; }
            Wb.tipDone((resp && resp.msg) || '已同步到试算平衡');
            if (Wb.dataVer && Wb.dataVer.set) Wb.dataVer.set(VER_KEY, String(Date.now()));
          }
        });
      });
    }

    Wb.apply(app, {
      reload: load,
      save: save,
      importFromArchive: importFromArchive,
      syncToTrial: syncToTrial,
      onChange: markDirty,
      onCellEdit: onCellEdit
    });

    load();
  }

  Wb.apply(Wb, { SupplierOpening: { install: install } });
})(typeof window !== 'undefined' ? window : this);
