/**
 * size_system.js - 码制管理（配码维护 + 鞋码绑定）
 *
 * 布局：上方配码维护表 grid1（首列勾选），勾选某行 →
 *      下方鞋码绑定表 grid2（横向 28~53 各一列）才显示并加载该行绑定；
 *      勾选多行时下方只显示「第一个勾中行」的绑定；勾选鞋码格即时保存到 wb_size_bind。
 * 关键：init 必须把真实方法挂回 app，覆盖 XWL 同步空占位方法，否则按钮/事件点到空函数。
 */
(function () {
  'use strict';

  var app, xpath, curMainSid = null, curMainRow = null, bindSaving = false, bulkSaving = false;

  function g1() { return app && app.grid1; }
  function g2() { return app && app.grid2; }

  function setDirty(on) {
    if (app && app.saveBtn) app.saveBtn.disabled = !on;
  }

  // 框架标准：cascade 遍历行，收集勾选（按 field 字段），保持界面自上而下顺序
  function checkedRows(grid, field) {
    var rows = [];
    if (!grid || !grid.cascade) return rows;
    field = field || 'checked';
    grid.cascade(function (it) {
      if (it && it.data && Wb.parseBool(it.data[field])) rows.push(it);
    });
    return rows;
  }

  function reloadMain() { if (g1()) g1().reload(); }

  // 刷新上方表格后恢复所有已勾中的行。
  // checked 只是前端临时字段，服务端不保存；不恢复的话，操作下方鞋码表时上方勾选会消失。
  function restoreMainChecks(keep) {
    var grid = g1();
    if (!grid) return;
    grid.cascade(function (it) {
      var sid = it && it.data && it.data.sid != null ? String(it.data.sid) : '';
      if (!sid || !keep[sid]) return;
      it.data.checked = 1;
      if (it.setChecked) it.setChecked('checked', true);
    });
    if (curMainSid && app && app.dTitle) {
      var row = grid.findItem('sid', curMainSid);
      if (row) {
        app.dTitle.text = '当前配码：' + (row.data.code || '') + ' · ' +
          (row.data.title || '') + ' · 已绑 ' + bindCount(row.data) + ' 码';
      }
    }
  }

  function reloadMainKeepCheck() {
    var grid = g1();
    if (!grid) return;
    var keep = {};
    grid.cascade(function (it) {
      if (it && it.data && it.data.sid != null && Wb.parseBool(it.data.checked))
        keep[String(it.data.sid)] = 1;
    });
    grid.reload({}, function () { restoreMainChecks(keep); });
  }

  // 表格内直接编辑：grid.sync 批量提交到服务端 save
  function syncGrid(grid, xaction, msg, afterSaved) {
    if (!grid) return;
    grid.sync({
      url: xpath + '/actions&xaction=' + xaction,
      success: function () {
        setDirty(false);
        Wb.tipSucc(msg);
        if (afterSaved) afterSaved();
      },
      failure: function (resp) { Wb.error('保存失败：' + resp); }
    });
  }

  // ===== 鞋码绑定：勾选上方行才显示下方表 =====
  function bindCount(data) {
    var s = data && data.bind_info;
    if (!s) return 0;
    return String(s).split(',').filter(function (x) { return x && x.trim(); }).length;
  }

  function showBindArea(on) {
    if (app && app.dTitle) app.dTitle.visible = !!on;
    if (app && app.bindTbar) app.bindTbar.visible = !!on;
    if (g2()) g2().visible = !!on;
  }

  // 主表勾选变化 → 有勾选行则显示下方表并加载「第一个勾中行」的绑定；无则隐藏
  function onMainCheck() {
    var rows = checkedRows(g1(), 'checked');
    var row = rows.length ? rows[0] : null;   // 多行勾选时只取第一个
    if (!row) {
      curMainSid = null;
      curMainRow = null;
      showBindArea(false);
      return;
    }
    curMainRow = row;
    curMainSid = row.data && row.data.sid ? row.data.sid : null;
    showBindArea(true);
    var data = row.data || {};
    if (app.dTitle) {
      app.dTitle.text = '当前配码：' + data.code + ' · ' + (data.title || '') + ' · 已绑 ' + bindCount(data) + ' 码';
    }
    if (g2()) g2().reload();
  }

  // 横向绑定表加载前注入参数：当前配码行 sid（上下联动）
  function beforeLoadBind(params) {
    if (!params) return true;
    params.main_sid = curMainSid || '';
    // 参照码只做预览：把暂存鞋码传给服务端，服务端按下表勾选返回，不改数据库
    if (curMainRow && curMainRow.data && curMainRow.data._refBindSet) {
      params.preview_ref = 1;
      params.ref_codes = String(curMainRow.data._refBindCodes || '');
    } else {
      delete params.preview_ref;
      delete params.ref_codes;
    }
    return true;
  }

  // 主表编辑统一入口：勾选行仍走上下联动；参照码只取鞋码做预览，不写库
  function onMainEdit(value, row, column) {
    if (!column) return;
    // 勾选行（仅联动查看鞋码）与参照码（仅预览、不入库）不算数据变更，不点亮未保存标记
    if (column.fieldName === 'checked') { onMainCheck(); return; }
    if (column.fieldName === 'ref_code') { applyRefCode(value, row); return; }
    setDirty(true);
  }

  // 参照码选中后：读该标题对应行的鞋码绑定，暂存到当前行仅供下方表格预览
  function applyRefCode(title, row) {
    if (!row || !row.data) return;
    var name = title == null ? '' : String(title);
    Wb.ajax({
      url: xpath + '/actions&xaction=selectBindCodesByTitle',
      params: { title: name },
      json: true,
      success: function (resp) {
        var codes = resp && resp.codes != null ? String(resp.codes) : '';
        var patch = { _refBindSet: 1, _refBindCodes: codes, bind_info: codes };
        if (row.set) row.set(patch);
        else Wb.apply(row.data, patch);
        setDirty(true);
        if (curMainRow === row && g2()) g2().reload();
      },
      failure: function (resp) { Wb.error('参照码联动失败：' + resp); }
    });
  }

  // 网格 4 行 × 13 列 → 鞋码值：行号*13 + (列号-1) = 索引，28 + 索引*0.5。
  // 纯算术定位，无数组、无循环。后端每行返 row_no，列 fieldName=c1..c13。
  function cellToSize(rowNo, fieldName) {
    if (rowNo == null || !fieldName) return '';
    var m = /^c(\d+)$/.exec(fieldName);
    if (!m) return '';
    var idx = Number(rowNo) * 13 + (parseInt(m[1], 10) - 1);
    if (idx < 0 || idx > 50) return '';
    var v = 28 + idx * 0.5;
    return (v % 1 === 0) ? String(v) : v.toFixed(1);
  }

  // 单个鞋码格勾选变化：只改前端数据并标记脏，点「保存」才统一写库
  function onSizeCellEdit(value, row, column) {
    if (!row || !column || !row.data || !column.fieldName) return;
    var sizeCode = cellToSize(row.data.row_no, column.fieldName);
    if (!sizeCode) return;                       // 最后一行多余空格，忽略
    row.data[column.fieldName] = value ? 1 : 0;
    setDirty(true);
  }

  // 全选 / 取消全选：只改前端全部格子并标记脏，点「保存」才统一写库
  function selectAllSizes(checked) {
    var grid = g2();
    if (!grid) return;
    var v = checked ? 1 : 0;
    grid.cascade(function (it) {
      if (!it || !it.data) return;
      for (var n = 1; n <= 13; n++) {
        var f = 'c' + n;
        if (!cellToSize(it.data.row_no, f)) continue;
        it.data[f] = v;
        if (it.setChecked) it.setChecked(f, !!checked);
      }
    });
    setDirty(true);
  }

  // 保存当前配码行的鞋码绑定：收集网格勾中格 → 逗号串交后端全量重建（先删后建）
  // 参照码预览态不落库，避免把预览值写入。
  function saveCurrentBind(after) {
    if (!curMainSid || !g2()) { if (after) after(); return; }
    if (curMainRow && curMainRow.data && curMainRow.data._refBindSet) {
      if (after) after();
      return;
    }
    var codes = [];
    g2().cascade(function (it) {
      if (!it || !it.data) return;
      for (var n = 1; n <= 13; n++) {
        var f = 'c' + n;
        if (Wb.parseBool(it.data[f])) {
          var sz = cellToSize(it.data.row_no, f);
          if (sz) codes.push(sz);
        }
      }
    });
    Wb.ajax({
      url: xpath + '/actions&xaction=saveBind',
      params: { main_sid: curMainSid, codes: codes.join(',') },
      form: true,
      success: function () { if (after) after(); },
      failure: function (resp) { Wb.error('鞋码绑定保存失败：' + resp); }
    });
  }

  // 配码编号：已用 CM 日期流水号（含尚未保存的新行）拼成逗号串交给服务端，服务端按最小缺失流水返回。
  // 前端不维护号段数组；连续新增用队列串行，保证第2次请求能看到第1次新行的编号。
  function usedCodeText(grid) {
    var used = [];
    if (grid && grid.cascade) {
      grid.cascade(function (it) {
        var v = it && it.data && it.data.code != null ? String(it.data.code).trim() : '';
        if (/^CM\d{8}\d{3,}$/.test(v)) used.push(v);
      });
    }
    return used.join(',');
  }

  var codeCallbacks = [];
  function pumpNextCode() {
    if (!codeCallbacks.length) return;
    var cb = codeCallbacks[0];
    Wb.ajax({
      url: xpath + '/actions&xaction=nextCode',
      params: { used: usedCodeText(g1()) },
      json: true,
      success: function (resp) {
        codeCallbacks.shift();
        if (cb) cb(resp && resp.code != null ? String(resp.code) : '');
        pumpNextCode();
      },
      failure: function (resp) {
        codeCallbacks.shift();
        Wb.error('配码编号生成失败：' + resp);
        if (cb) cb('');
        pumpNextCode();
      }
    });
  }
  function withNextCode(cb) {
    codeCallbacks.push(cb);
    if (codeCallbacks.length === 1) pumpNextCode();
  }

  // 表格内新增一行：追加到末尾（addRecord 第2参 true = append）
  function addRowTo(grid) {
    if (!grid || !grid.addRecord) return;
    withNextCode(function (code) {
      if (!app || app.grid1 !== grid) return;
      grid.addRecord({ code: code }, true);
      setDirty(true);
    });
  }

  // 在选中行之前插入一行：addRecord 第2参传 ViewItem = insertDataBefore
  function insertRowTo(grid) {
    if (!grid || !grid.addRecord) return;
    var rows = checkedRows(grid, 'checked');
    if (!rows.length) { Wb.tipSelect(); return; }
    var anchor = rows[0];
    withNextCode(function (code) {
      if (!app || app.grid1 !== grid) return;
      grid.addRecord({ code: code }, anchor);
      setDirty(true);
    });
  }

  // 删除：空白新增行本地撤销；已入库行收集数据交服务端 del（含级联删绑定）
  function removeRows(grid) {
    if (!grid) return;
    var all = checkedRows(grid, 'checked');
    if (!all.length) { Wb.tipSelect(); return; }
    var saved = all.filter(function (r) { return r.data && r.data.sid; });
    var fresh = all.filter(function (r) { return !r.data || !r.data.sid; });

    function revertFresh() {
      fresh.forEach(function (r) {
        r.isNew = true;
        if (r.destroy) r.destroy();
      });
      if (grid.pagingBar) {
        grid.total = Math.max(0, (grid.total || 0) - fresh.length);
        grid.pagingBar.updateInfo();
      }
    }

    // 只撤销未保存新增行：勾选对象没了，下方绑定表同步隐藏（与已入库删除路径一致）
    if (!saved.length) {
      revertFresh();
      curMainSid = null; curMainRow = null; showBindArea(false);
      Wb.tipSucc('已撤销 ' + fresh.length + ' 行未保存的新增');
      return;
    }

    Wb.confirm('确定删除选中的 ' + saved.length + ' 行吗？' +
      (fresh.length ? '（另有 ' + fresh.length + ' 行新增将被撤销）' : ''), function () {
      Wb.ajax({
        url: xpath + '/actions&xaction=del',
        params: { del: saved.map(function (r) { return { sid: r.data.sid }; }) },
        form: true,
        success: function () {
          revertFresh();
          grid.reload();
          setDirty(false);
          curMainSid = null; curMainRow = null; showBindArea(false);
          Wb.tipSucc('删除成功');
        },
        failure: function (resp) { Wb.error('删除失败：' + resp); }
      });
    });
  }

  function onCellEdit() { setDirty(true); }

  // ===== 工具栏动作 =====
  function doReload() {
    if (!confirmUnsaved()) return;
    setDirty(false);
    reloadMain();
    curMainSid = null;
    showBindArea(false);
  }
  function doSave() {
    // 顶部「另存」旁的「保存」：主表 + 下方鞋码绑定一起生效
    syncGrid(g1(), 'save', '保存成功', function () {
      saveCurrentBind(function () {
        // 参照码联动只预览不入库，保存后刷新回数据库真实值
        curMainRow = null;
        reloadMainKeepCheck();
        if (g2()) g2().reload();
      });
    });
  }
  // 主表子工具栏「保存行」：只保存上方主表，不触碰下方鞋码绑定（下方勾选需点顶部「保存」才生效）
  function saveRow() {
    syncGrid(g1(), 'save', '保存成功', function () {
      reloadMainKeepCheck();
      if (curMainSid && g1()) {
        var row = g1().findItem('sid', curMainSid);
        if (row) curMainRow = row;
      }
    });
  }
  function doSaveAs() {
    var grid = g1();
    var rows = checkedRows(grid, 'checked');
    if (!rows.length) { Wb.tipSelect(); return; }
    var copy = Object.assign({}, rows[0].data);
    delete copy.sid;
    delete copy.checked;
    delete copy.bind_info;
    delete copy._refBindSet;
    delete copy._refBindCodes;
    copy.title = String(copy.title || '') + '(副本)';
    withNextCode(function (code) {
      if (!app || app.grid1 !== grid) return;
      copy.code = code;
      grid.addRecord(copy, true);
      setDirty(true);
      Wb.tipSucc('已复制为新行，编号自动生成，请点「保存」');
    });
  }
  function doEdit() {
    var rows = checkedRows(g1(), 'checked');
    if (!rows.length) { Wb.tipSelect(); return; }
    if (rows[0].select) rows[0].select();
  }
  function doCancel() {
    // 有未保存修改时用框架现成的三选确认框（是/否/取消）
    if (!confirmUnsaved()) return;
    setDirty(false);
    reloadMain();
    curMainSid = null;
    showBindArea(false);
    Wb.tipSucc('已取消未保存的修改');
  }
  function doDel() { removeRows(g1()); }

  // 是否有未保存修改：保存按钮非禁用即视为有改动（与框架 saveConfirm 一致）
  function hasDirty() {
    var btn = app && app.saveBtn;
    return !!(btn && !btn.disabled);
  }
  // 框架现成的未保存询问组件：是→保存，否→放弃修改并刷新，取消→留在编辑页
  function confirmUnsaved() {
    if (!hasDirty()) return true;
    Wb.choose('有未保存的修改，是否保存？', function (btn) {
      if (btn == 'yes') doSave();
      else if (btn == 'no') { setDirty(false); reloadMain(); }
    });
    return false;
  }
  // 表格重新加载前（刷新/翻页/查询）拦截：有未保存修改则询问，返回 false 阻止本次加载
  function beforeLoad() { return confirmUnsaved(); }

  Wb.apply(Wb, {
    SizeSystem: {
      init: function (a, xp) {
        app = a; xpath = xp;
        // 覆盖 XWL 里的同步空占位方法，按钮/事件才会真正生效
        Wb.apply(app, {
          reload: doReload,
          save: doSave,
          saveRow: saveRow,
          saveAs: doSaveAs,
          edit: doEdit,
          cancel: doCancel,
          del: doDel,
          add: function () { addRowTo(g1()); },
          addRow: function () { addRowTo(g1()); },
          insertRow: function () { insertRowTo(g1()); },
          delRow: function () { removeRows(g1()); },
          onCellEdit: onCellEdit,
          beforeLoad: beforeLoad,
          onMainCheck: onMainCheck,
          onMainEdit: onMainEdit,
          beforeLoadBind: beforeLoadBind,
          onSizeCellEdit: onSizeCellEdit,
          selectAllSizes: selectAllSizes
        });
        setDirty(false);
        showBindArea(false);
        // 右键菜单：冻结此列 / 网格信息 / 复制列名（与其他档案页一致）
        Wb.load('@archive/archive_common.js', function () {
          if (Wb.CrudPage && Wb.CrudPage.installContextMenu)
            Wb.CrudPage.installContextMenu(g1());
        });
        // 列宽 / 列顺序 / 冻结 自动记忆
        Wb.load('@archive/grid_col_width_store.js', function () {
          if (Wb.ColWidthStore) Wb.ColWidthStore.install(g1());
        });
      }
    }
  });
})();
