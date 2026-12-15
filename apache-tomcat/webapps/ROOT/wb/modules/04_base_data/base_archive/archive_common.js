/**
 * 基础档案页 CRUD 公共组件（配置即用）
 * ------------------------------------------------------------------
 * 页面 initialize 里只需一行配置，增删改查能力全部由本组件提供：
 *
 *   Wb.load('./archive_common.js', () => Wb.CrudPage.install(app, {
 *     xpath: xpath,
 *     required: [['material_code', '材料编码'], ...],  // 必填项，按列顺序
 *     addDefaults: { status: '启用' },                  // 新增行默认值（可选）
 *     failureMap: { material_code: '编码重复...' },     // 后端错误文案映射（可选）
 *     dialogEdit: true,                                 // 增/改走弹窗（可选，默认表格内编辑）
 *     detailView: true,                                 // 启用 app.showDetail(rowData) 只读详情弹窗（可选）
 *     pageSize: 20,                                     // 每页条数（可选，默认 20）
 *     searchDelay: 300,                                 // 搜索防抖毫秒（可选，默认 300；0=不防抖）
 *     searchBoxes: [                                    // 搜索框配置（参数名=控件cid，字段=匹配列）
 *       { cid: 'searchName', fields: ['material_name'] },
 *       { cid: 'searchCode', fields: ['material_code'] }
 *     ],
 *     onSaved: fn                                       // 保存成功回调（可选）
 *   }));
 *
 * 约定 CID：grid1（表格）、saveBtn（保存按钮）、checked（勾选列）、editWin（编辑弹窗）
 * 提供的 app 方法：
 *   app.add()   新增   app.del() 删除勾选（未提交的新增行走本地撤销，不访问数据库）   app.save() 保存（含必填校验）
 *   app.reload() 刷新   app.reset() 页面重置   app.query() 查询    app.onChange() 启用保存按钮
 *   app.validateRequired() 校验             app.beforeLoad() 未保存拦截
 *   app.edit()  编辑（勾选行 -> 弹窗/表格内）  app.deleteChecked() = del（兼容旧名）
 *   app.showDetail(rowData) 只读详情弹窗（cfg.detailView=true 时可用）
 */
(function () {
  'use strict';

  var GRID = 'grid1';
  var SAVE_BTN = 'saveBtn';
  var CHECKED = 'checked';
  var EDIT_WIN = 'editWin';

  function install(app, cfg) {
    cfg = cfg || {};
    var xpath = cfg.xpath;
    var required = cfg.required || [];
    var pageSize = cfg.pageSize || 20;

    function grid() { return app[GRID]; }

    // 分页：统一设置每页条数。beforeload 在框架读取 pageSize 之前触发，
    // 每次加载前都设一次，确保首次加载和刷新/查询都按 pageSize 分页。
    function applyPageSize() {
      var g = grid();
      if (g && g.pageSize !== pageSize) g.pageSize = pageSize;
    }
    applyPageSize();

    // 收集勾选行
    function checkedRows() {
      var rows = [];
      grid().cascade(function (it) {
        if (Wb.parseBool(it.data[CHECKED])) rows.push(it);
      });
      return rows;
    }
    app.checkedRows = checkedRows;

    // 任何变更 -> 启用保存按钮
    app.onChange = function () {
      if (app[SAVE_BTN]) app[SAVE_BTN].disabled = false;
    };

    // 删：以 sid 为入库凭据——有 sid 走服务端删除；无 sid 的空白新增行纯前端撤销（不访问数据库）。
    // 这样既不预生成临时 sid（避免污染入库数据 / 误判 isEdit），也不用改服务端。
    app.del = function () {
      var all = checkedRows();
      if (!all.length) { Wb.tipSelect(); return; }

      var saved = all.filter(function (r) { return r.data && r.data.sid; });   // 已入库 -> 服务端删除
      var fresh = all.filter(function (r) { return !r.data || !r.data.sid; }); // 前端空白新增行 -> 撤销

      // 撤销未提交的新增行：用框架原生 destroy()。框架 onRemoveData 对 isNew 行
      // 不会记入 removedRows，因此纯前端移除、不会被后续 sync 当成删除提交；
      // 显式置 isNew=true 兜底，并同步分页计数。
      function revertFresh() {
        if (!fresh.length) return;
        var g = grid();
        fresh.forEach(function (r) {
          r.isNew = true;
          if (r.destroy) r.destroy();
        });
        if (g && g.pagingBar) {
          g.total = Math.max(0, (g.total || 0) - fresh.length);
          g.pagingBar.updateInfo();
        }
      }

      // 只勾了空白新增行：直接撤销，不弹确认、不访问数据库
      if (!saved.length) {
        revertFresh();
        Wb.tipSucc('已撤销 ' + fresh.length + ' 行未保存的新增');
        return;
      }

      // 混合勾选：确认后删库里的记录，同时撤销前端空白新增行
      Wb.confirm('确定删除选中的 ' + saved.length + ' 条记录？' +
        (fresh.length ? '（另有 ' + fresh.length + ' 行未保存的新增将被撤销）' : ''), function () {
        Wb.ajax({
          url: xpath + '/actions&xaction=del',
          params: { del: saved.map(function (r) { return r.data; }) },
          form: true,
          success: function () {
            revertFresh();
            grid().reload();
            Wb.tipSucc('删除成功');
          }
        });
      });
    };

    // 清空所有搜索框（reset 与 setCategory「全部分类」共用）
    function clearSearchBoxes() {
      searchBoxes.forEach(function (s) {
        var box = app[s.cid];
        if (!box) return;
        if (Wb.isFunction(box.clear)) box.clear();
        else if ('value' in box) box.value = '';
      });
    }

    // 查 / 刷新（只作用于当前表格）
    app.reload = function () { grid().reload(); };

    // 页面重置：清空搜索框 + 取消勾选 + 丢弃未保存修改 + 回到第一页重新加载。
    // 用 load() 而非 reload()：reload 会带上 lastParams（残留上次搜索条件），load 则是干净加载。
    app.reset = function () {
      // 取消排队中的防抖查询，避免重置后又触发一次旧条件搜索
      if (Wb.cancelDelay) Wb.cancelDelay(doQuery, app);
      // 1) 清空所有搜索框
      clearSearchBoxes();
      // 2) 取消所有勾选
      grid().cascade(function (it) {
        if (it.data && it.data[CHECKED] !== undefined) {
          it.data[CHECKED] = false;
          if (it.update) it.update(it.data);
        }
      });
      // 3) 丢弃未保存修改：保存按钮置灰，避免 beforeLoad 弹出保存询问
      if (app[SAVE_BTN]) app[SAVE_BTN].disabled = true;
      // 4) 干净加载（load 不合并 lastParams，keepPageIndex 默认 false → 回到第一页）
      grid().load();
    };

    // 搜索框功能（配置驱动）：
    //   searchBoxes: [{ cid: 'searchName', fields: ['material_name'] }, ...]
    //   - cid 既是搜索框控件 id，也是传给服务端的参数名（Wb.getValue 用 cid 作参数名）
    //   - fields 是该参数要匹配的数据库字段，随请求传给服务端，服务端按白名单拼 OR 条件
    // 搜索框控件仍声明在各页 XWL；这里统一收集值、带防抖、下发字段映射，两页共用一份实现。
    var searchBoxes = cfg.searchBoxes || [{ cid: 'search', fields: cfg.searchFields || null }];
    var SEARCH_DELAY = cfg.searchDelay || 300;
    app.searchBoxes = searchBoxes;
    app.searchBox = function (cid) { return app[cid || searchBoxes[0].cid]; };
    function doQuery() {
      var comps = searchBoxes.map(function (s) { return app[s.cid]; }).filter(Boolean);
      // 字段映射随请求下发，服务端据此拼 where；未配置 fields 时走各页服务端默认逻辑
      var fieldMap = {};
      searchBoxes.forEach(function (s) { if (s.fields) fieldMap[s.cid] = s.fields; });
      var params = Object.keys(fieldMap).length ? { __searchFields: JSON.stringify(fieldMap) } : {};
      // 分类树筛选：material_tree.js 设置 app.categoryFilters（当前节点+所有后代分类名）
      // 下发数组给服务端统一做「全称<->简称」同义词展开与双向包含匹配
      if (app.categoryFilters && app.categoryFilters.length) {
        params.categoryFilters = JSON.stringify(app.categoryFilters);
        params.categoryFilter = app.categoryFilter || app.categoryFilters[0];
      } else if (app.categoryFilter) {
        // 兼容单值调用
        params.categoryFilter = app.categoryFilter;
      }
      grid().delayLoad({ comps: comps, params: params });
    }
    app.query = function () {
      // doQuery.delay 内部会 cancelDelay，天然防抖（同一 app 作用域）
      if (SEARCH_DELAY > 0) doQuery.delay(app, SEARCH_DELAY);
      else doQuery();
    };

    /* ===== 左侧分类树筛选（可选，由 material_tree.js 驱动） ===== */
    // 设置当前分类并立即查询；name 为空表示"全部分类"（同时清空搜索框）
    app.setCategory = function (categoryName, names) {
      app.categoryFilter = categoryName || '';
      app.categoryFilters = names && names.length ? names.slice() : [];
      if (!categoryName && app.searchBoxes) {
        // 全部分类：清空各搜索框，避免残留值导致结果不是全部
        clearSearchBoxes();
      }
      app.query();
    };

    // 必填校验：按列顺序收集所有未填字段，一次性弹窗
    app.validateRequired = function () {
      var rows = [];
      grid().cascade(function (it) { rows.push(it.data); });
      var missing = [];
      required.forEach(function (pair) {
        if (rows.some(function (r) { return Wb.isEmpty(r[pair[0]]); })) missing.push(pair[1]);
      });
      if (missing.length) {
        Wb.error(missing.join('，') + '未填写，请先填写完成再保存');
        return false;
      }
      return true;
    };

    // 改 / 保存（先必填校验，再同步）
    app.save = function (callback) {
      if (!app.validateRequired()) return;
      grid().sync({
        url: xpath + '/actions&xaction=save',
        success: function () {
          if (app[SAVE_BTN]) app[SAVE_BTN].disabled = true;
          Wb.tipSucc('保存成功');
          if (cfg.onSaved) cfg.onSaved();
          if (callback) callback();
        },
        failure: function (resp) {
          var r = String(resp);
          var low = r.toLowerCase();
          if (cfg.failureMap) {
            for (var key in cfg.failureMap) {
              if (Object.prototype.hasOwnProperty.call(cfg.failureMap, key) &&
                  low.indexOf(key.toLowerCase()) >= 0) {
                Wb.error(cfg.failureMap[key]);
                return;
              }
            }
          }
          Wb.error('保存失败：' + resp);
        }
      });
    };

    // 刷新前：确保分页条数 + 有未保存修改则询问
    app.beforeLoad = function () {
      applyPageSize();
      var saveBtn = app[SAVE_BTN];
      if (saveBtn && !saveBtn.disabled) {
        Wb.choose('有未保存的修改，是否保存？', function (btn) {
          if (btn == 'yes') app.save(function () { grid().reload(); });
          else if (btn == 'no') { saveBtn.disabled = true; grid().reload(); }
        });
        return false;
      }
      return true;
    };

    // ===== 弹窗（dialogEdit） =====
    var editWin = app[EDIT_WIN];
    var useDialog = !!(cfg.dialogEdit && editWin);
    var editingRow = null;   // 编辑行；null=新增
    var editSnapshot = null; // 打开时的表单快照，用于判断是否有改动

    // 弹窗提交：写库 + 更新/追加行
    function submitDialogEdit() {
      var values = Wb.getValue(editWin);
      var missing = [];
      required.forEach(function (pair) {
        if (Wb.isEmpty(values[pair[0]])) missing.push(pair[1]);
      });
      if (missing.length) {
        Wb.error(missing.join('，') + '未填写，请先填写完成再保存');
        return;
      }
      var params = Object.assign({}, values);
      params.sid = editingRow && editingRow.data ? editingRow.data.sid : (params.sid || Wb.getId());
      delete params.checked;
      var isEdit = !!(editingRow && editingRow.data && editingRow.data.sid);
      Wb.ajax({
        url: xpath + '/actions&xaction=' + (isEdit ? 'edit' : 'add'),
        params: params,
        json: true,
        success: function (resp) {
          if (isEdit && editingRow && editingRow.update)
            editingRow.update(Object.assign({}, editingRow.data, values));
          else
            grid().appendRecord(Object.assign({}, values, resp || {}));
          editWin._crudSkipClose = true;
          editWin.hide();
          Wb.tipSucc('保存成功');
          if (cfg.onSaved) cfg.onSaved();
        },
        failure: function (resp) {
          Wb.error('保存失败：' + resp);
        }
      });
    }

    // 打开弹窗：row 为空表示新增
    function openDialog(row) {
      restoreFromDetail();  // 若上一次是详情模式，先恢复可编辑
      editingRow = row || null;
      var data = row && row.data ? row.data : (cfg.addDefaults || {});
      editWin._crudSkipClose = false;
      Wb.setValue(editWin, data);
      editSnapshot = JSON.stringify(Wb.getValue(editWin));
      editWin.show();
      editWin.resetScroll?.();
    }

    // 增：弹窗模式走空表单，否则表格新增行
    app.add = function () {
      if (useDialog) openDialog(null);
      else grid().addRecord(cfg.addDefaults || {});
    };

    // ===== 只读详情弹窗（cfg.detailView === true） =====
    // 复用编辑弹窗：填入该行数据 -> 全部字段禁用 -> 隐藏取消按钮 -> 确定仅关闭不保存。
    // 关闭后自动恢复字段可编辑、取消按钮显示、保存型 okHandler，供下次新增/编辑使用。
    var detailMode = false;

    function detailFieldControls() {
      var list = [];
      if (!editWin || !editWin.cascade) return list;
      editWin.cascade(function (c) {
        if (!c || !c.cid) return;
        if (c.cid === 'ok' || c.cid === 'cancel' || c.cid === 'generalTitle') return;
        if ('disabled' in c) list.push(c);
      });
      return list;
    }
    function setDetailFieldsDisabled(disabled) {
      detailFieldControls().forEach(function (c) { c.disabled = disabled; });
    }
    function setCancelVisible(visible) {
      if (!editWin || !editWin.downWhole) return;
      var cancelBtn = editWin.downWhole('cancel');
      if (cancelBtn) cancelBtn.visible = visible;
    }
    function restoreFromDetail() {
      if (!detailMode) return;
      detailMode = false;
      setDetailFieldsDisabled(false);
      setCancelVisible(true);
      editWin.okHandler = function () { submitDialogEdit(); };
    }

    app.showDetail = function (data) {
      if (!useDialog || !cfg.detailView || !editWin) return;
      detailMode = true;
      Wb.setValue(editWin, data || {});
      setDetailFieldsDisabled(true);   // 内容不可编辑
      setCancelVisible(false);         // 底部只留确定按钮
      editWin.okHandler = function () { editWin._crudSkipClose = true; editWin.hide(); };
      editWin._crudSkipClose = false;
      editSnapshot = JSON.stringify(Wb.getValue(editWin));
      editWin.show();
      editWin.resetScroll?.();
    };

    if (useDialog) {
      editWin.okHandler = function () { submitDialogEdit(); };

      // 详情弹窗关闭后恢复为可编辑/保存模式（resetDialog 的 hide 处理之后执行）
      editWin.on('hide', restoreFromDetail);

      // 关闭拦截：有改动则提示是否保存
      editWin.on('beforeclose', function () {
        if (editWin._crudSkipClose) { editWin._crudSkipClose = false; return true; }
        var changed = JSON.stringify(Wb.getValue(editWin)) !== editSnapshot;
        if (!changed) return true;
        Wb.choose('是否保存修改？', function (btn) {
          if (btn == 'yes') submitDialogEdit();
          else if (btn == 'no') {
            editWin._crudSkipClose = true;
            editWin.close();
          }
        });
        return false;
      });

      app.edit = function () {
        var rows = checkedRows();
        if (!rows.length) { Wb.tipSelect(); return; }
        openDialog(rows[0]);
      };
    } else {
      // 表格内编辑：让勾选行进入编辑状态
      app.edit = function () {
        var rows = checkedRows();
        if (!rows.length) { Wb.tipSelect(); return; }
        grid().startEdit(rows[0], grid().firstEditableColumn || '2');
      };
    }

    // 兼容旧名
    app.deleteChecked = app.del;

    // 右键列头/单元格弹出「冻结列」菜单（可选：cfg.contextFreeze === true 才启用）
    // 借用框架原生能力：view.findColumnByEl(el) 反查列对象，col.freeze 切换（setter 自动重建列）
    if (cfg.contextFreeze === true)
      installFreezeMenu(grid());

    // 列状态（列宽/顺序/冻结）自动保存到数据库：模块内部按 grid.stateId 判断是否生效
    Wb.load('@archive/grid_col_width_store.js', function () {
      if (Wb.ColWidthStore) Wb.ColWidthStore.install(grid());
    });
  }

  /**
   * 给表格安装右键「冻结列」菜单。
   * - 右键数据行单元格 -> 找到对应列，弹出菜单「冻结此列 / 取消冻结此列」
   * - 点击菜单切换 col.freeze，框架自动重排冻结列
   * - 右键非单元格区域（工具条、空白）不弹菜单
   */
  function installFreezeMenu(grid) {
    if (!grid || grid._freezeMenuInstalled) return;
    grid._freezeMenuInstalled = true;

    // 用框架原生的 contextMenu 机制（与 example/comps/grid.xwl、sys/file/browser 一致）：
    // 框架自己负责右键监听、坐标换算、显示与隐藏，并把命中的单元格放到 menu.contextTarget。
    // 之前用原生 DOM 绑 grid.el + grid.view 反查的方式不可靠，是「右键没菜单」的根因。
    var targetCol = null;   // 冻结列用：flex 列(width<0)会被过滤掉
    var copyCol = null;     // 复制列名用：任意列都可复制，不受冻结的 width 限制

    // 从框架给的 contextTarget 反查列对象：
    // 1) findColumnByEl 走框架原生反查（数据行单元格）
    // 2) 表头单元格兜底：按 td 在行内索引映射 grid.view.leafColumns
    function resolveCol(el) {
      if (!el) return null;
      var col = null;
      try { col = grid.findColumnByEl(el); } catch (ex) {}
      if (!col && el.closest) {
        var td = el.closest('td, th, [class*=w-grid-cell]');
        if (td && td.parentNode) {
          var idx = Array.prototype.indexOf.call(td.parentNode.children, td);
          var cols = (grid.view && grid.view.leafColumns) || grid.leafColumns;
          if (cols && idx >= 0 && idx < cols.length) col = cols[idx];
        }
      }
      return col;
    }

    var freezeItem = {
      text: '冻结此列',
      cid: 'freezeColItem',
      icon: 'lock',
      handler: function () {
        if (!targetCol) return;
        var col = targetCol;
        targetCol = null;
        col.freeze = !col.freeze;   // setter 自动重建列
        if (grid.saveColState) grid.saveColState();  // 同步列宽/顺序/冻结记忆
      }
    };
    // 「网格信息」：打开列显示配置弹窗（列在下方，冻结列在上方）
    var gridInfoItem = {
      text: '网格信息',
      cid: 'gridInfoItem',
      icon: 'grid',
      handler: function () {
        Wb.load('@archive/grid_columns_dialog.js', function () {
          if (window.WbGridColumnsDialog) window.WbGridColumnsDialog.open(grid);
        });
      }
    };
    // 「复制列名」：复制当前右键命中列的表头名称到剪贴板（放在网格信息下方）。
    // 列显示名取 col.text（即 XWL 里的 text，如「材料编码」）；无文字回退到 fieldName。
    function writeClipboard(text) {
      // 优先用异步 Clipboard API；非安全上下文/无权限时回退到 textarea + execCommand
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(text).catch(function () { copyByExec(text); });
      } else {
        copyByExec(text);
      }
    }
    function copyByExec(text) {
      try {
        var ta = document.createElement('textarea');
        ta.value = text;
        ta.style.position = 'fixed';
        ta.style.left = '-9999px';
        document.body.appendChild(ta);
        ta.select();
        document.execCommand('copy');
        document.body.removeChild(ta);
      } catch (ex) {}
    }
    var copyColItem = {
      text: '复制',
      cid: 'copyColItem',
      icon: 'copy',
      handler: function () {
        if (!copyCol) return;
        var name = copyCol.text || copyCol.fieldName || '';
        if (!name) return;
        writeClipboard(String(name));
        Wb.tipSucc('已复制列名：' + name);
      }
    };

    var menu = new Wb.Menu({ autoDestroy: false, items: [freezeItem, '-', gridInfoItem, copyColItem] });

    // 菜单显示前（contextTarget 已就位）根据命中单元格算出目标列并刷新菜单文字。
    // 只有命中有效列才显示「冻结/取消冻结」项；命中工具条/空白则不显示，避免误触。
    menu.on('beforeshow', function () {
      try {
        var el = menu.contextTarget;
        var col = resolveCol(el);
        // 复制列名：任意命中列都可复制，不受 width 限制
        copyCol = col;
        // 冻结仅对固定宽度的叶子列有效；flex 列(width<0)跳过
        var freezeTarget = (col && col.width < 0) ? null : col;
        targetCol = freezeTarget;
        var label = freezeTarget && freezeTarget.freeze ? '取消冻结此列' : '冻结此列';
        var freezeItemComp = menu.downWhole && menu.downWhole('freezeColItem');
        if (freezeItemComp) { if (freezeItemComp.setText) freezeItemComp.setText(label); else freezeItemComp.text = label; }
        // 没命中有效列时隐藏「复制」，避免误点复制出空内容
        var copyItemComp = menu.downWhole && menu.downWhole('copyColItem');
        if (copyItemComp) copyItemComp.visible = !!col;
      } catch (ex) {
        // 任何异常都不能中断框架的 show() 流程，否则菜单又弹不出来
        targetCol = null;
        copyCol = null;
      }
    });

    // 关键：交给框架绑定。grid.contextMenu 会在右键时触发 onContextmenu ->
    // menu.contextTarget$ = e.target -> menu.showAt(e.x, e.y)，菜单一定能弹出。
    grid.contextMenu = menu;
  }

  Wb.CrudPage = { install: install, installContextMenu: installFreezeMenu };
  Wb.ArchiveCommon = Wb.CrudPage; // 旧调用兼容
})();
