/**
 * 样版档案 - 部件用量明细表格
 *
 * 行为：
 *   1. 编辑弹窗下方常驻「部件用量」明细表格，可增删行、就地填写；
 *   2. 用户编辑时把明细序列化成 JSON 写入隐藏字段 parts_json，随弹窗一起保存；
 *   3. 打开弹窗（新增/编辑）时用 parts_json 回填明细；
 *      编辑已有样版时，若隐藏字段为空则按主表 sid 请求服务端明细回填；
 *   4. 保存由通用 CrudPage 完成（add/edit），服务端解析 parts_json 写明细表。
 *
 * 加载入口：sample_archive.xwl 的 initialize 里 Wb.load('./sample_archive.js', ...)
 */
(function () {
  'use strict';

  // 列定义：key=字段名，label=表头，type=input/number，width=列宽
  var COLS = [
    { key: 'part_name',     label: '部件名称', type: 'text',   w: '10em' },
    { key: 'material_name', label: '材料名称', type: 'text',   w: '12em' },
    { key: 'material_code', label: '材料编码', type: 'text',   w: '9em'  },
    { key: 'specification', label: '规格型号', type: 'text',   w: '10em' },
    { key: 'unit',          label: '单位',     type: 'text',   w: '5em'  },
    { key: 'qty',           label: '单双用量', type: 'number', w: '7em'  },
    { key: 'price',         label: '单价',     type: 'number', w: '7em'  },
    { key: 'remark',        label: '备注',     type: 'text',   w: '12em' }
  ];

  function esc(v) {
    return String(v == null ? '' : v)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function parseParts(json) {
    var arr = [];
    try { arr = JSON.parse(json || '[]'); } catch (e) {}
    return Object.prototype.toString.call(arr) === '[object Array]' ? arr : [];
  }

  function install(app, xpath) {
    if (!app || app._sampleArchiveInstalled) return;
    app._sampleArchiveInstalled = true;

    var win = app.editWin;
    var hidden = app.parts_json;
    var panel = app.partsPanel;
    var sidBox = app.sample_no; // 仅用于判断新增/编辑不直接依赖，真实 sid 取 editWin 数据
    if (!win || !hidden || !panel) return; // 控件缺失静默降级，不影响 CRUD

    var host = panel.bodyEl || panel.el;
    if (!host) return;

    function hostEl() { return panel.bodyEl || panel.el; }

    // 当前正在编辑的主表 sid（弹窗 show 时从隐藏字段或行数据推断）
    function currentSid() {
      try {
        var v = Wb.getValue(win) || {};
        return v.sid || '';
      } catch (e) { return ''; }
    }

    // 从 DOM 收集表格行 -> 数组
    function collect() {
      var el = hostEl();
      var rows = [];
      if (!el) return rows;
      var trs = el.querySelectorAll('tbody tr[data-part-row]');
      for (var i = 0; i < trs.length; i++) {
        var rec = {};
        var tds = trs[i].querySelectorAll('td');
        COLS.forEach(function (c, ci) {
          var input = tds[ci] ? tds[ci].querySelector('input') : null;
          var val = input ? input.value : '';
          if (c.type === 'number') {
            val = String(val).trim() === '' ? '' : Number(val);
          }
          rec[c.key] = val;
        });
        // 跳过整行为空的行
        var any = COLS.some(function (c) {
          var v = rec[c.key];
          return v !== '' && v != null && !(typeof v === 'number' && isNaN(v));
        });
        if (any) rows.push(rec);
      }
      return rows;
    }

    // 序列化写入隐藏字段并点亮保存按钮
    function flush() {
      hidden.value = JSON.stringify(collect());
      if (app.onChange) app.onChange();
    }

    // 渲染表格（rows 为明细数组）
    function render(rows) {
      rows = rows || [];
      var headHtml = '', bodyHtml = '';
      COLS.forEach(function (c) {
        headHtml += '<th style="min-width:' + c.w + '">' + esc(c.label) + '</th>';
      });
      headHtml += '<th style="min-width:3em">操作</th>';

      rows.forEach(function (r, ri) {
        bodyHtml += '<tr data-part-row>';
        COLS.forEach(function (c) {
          var v = r[c.key] == null ? '' : r[c.key];
          var type = c.type === 'number' ? 'number' : 'text';
          var step = c.type === 'number' ? ' step="0.001"' : '';
          bodyHtml += '<td><input type="' + type + '" data-k="' + c.key + '"' + step +
            ' value="' + esc(v) + '" style="width:100%;box-sizing:border-box;"></td>';
        });
        bodyHtml += '<td><button type="button" data-del-row="' + ri + '">删</button></td>';
        bodyHtml += '</tr>';
      });

      var html = '<div class="sample-part-table">' +
        '<table><thead><tr>' + headHtml + '</tr></thead><tbody>' + bodyHtml +
        '</tbody></table>' +
        '<button type="button" data-add-row class="sample-part-add">+ 添加部件</button>' +
        '</div>';
      var el = hostEl();
      if (el) el.innerHTML = html;
    }

    // 添加一行
    function addRow() {
      var rows = collect();
      var blank = {};
      COLS.forEach(function (c) { blank[c.key] = ''; });
      rows.push(blank);
      render(rows);
      flush();
    }

    // 删除一行
    function delRow(idx) {
      var rows = collect();
      rows.splice(idx, 1);
      render(rows);
      flush();
    }

    // 事件委托：输入变化、增删行
    (function bind() {
      var el = hostEl();
      if (!el) return;
      el.addEventListener('click', function (e) {
        var t = e.target;
        if (!t) return;
        if (t.hasAttribute && t.hasAttribute('data-add-row')) { e.preventDefault(); addRow(); return; }
        var di = t.getAttribute && t.getAttribute('data-del-row');
        if (di != null) { e.preventDefault(); delRow(parseInt(di, 10)); return; }
      });
      el.addEventListener('input', function (e) {
        if (e && e.target && e.target.tagName === 'INPUT') flush();
      });
      el.addEventListener('change', function (e) {
        if (e && e.target && e.target.tagName === 'INPUT') flush();
      });
    })();

    // 弹窗显示：回填明细
    function refresh() {
      var rows = parseParts(hidden.value);
      var sid = currentSid();
      // 已有样版但隐藏字段为空：按 sid 请求服务端明细回填
      if (!rows.length && sid) {
        Wb.ajax({
          url: xpath + '/actions&xaction=selectParts',
          params: { main_sid: sid },
          json: true,
          success: function (resp) {
            render(parseParts(resp && resp.parts != null ? resp.parts : JSON.stringify(resp || [])));
            // 回填后同步隐藏字段：避免用户不改明细直接保存时把明细清空
            flush();
          },
          failure: function () { render([]); }
        });
        return;
      }
      render(rows);
      flush();
    }

    win.on('show', refresh);
    Wb.SampleArchive = { install: install, refresh: refresh, render: render, collect: collect };
  }

  Wb.SampleArchive = { install: install };
})();
