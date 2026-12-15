/**
 * 网格信息（列显示配置）弹窗
 * ------------------------------------------------------------------
 * 右键表格 -> 「网格信息」打开本弹窗，列出表格所有列，
 * 每列一个「显示」开关，勾选/取消后点「确定」把 col.visible 写回列对象，
 * 框架自动重建列（Wb.Column.visible setter -> refreshColumns）。
 *
 * 纯原生 DOM 实现，self-contained，不侵入框架组件树，
 * 与 archive_common.js 的右键菜单通过 window.WbGridColumnsDialog.open(grid) 协作。
 */
(function () {
  'use strict';

  var CSS_ID = 'wb-grid-cols-dialog-style';
  if (window.__wbGridColsDialog) return;
  window.__wbGridColsDialog = true;

  var CSS = ''
    + '.w-gcd-mask{position:fixed;inset:0;background:rgba(20,30,45,.42);z-index:99990;display:flex;'
    + 'align-items:center;justify-content:center;font-family:inherit;}'
    + '.w-gcd-win{width:min(980px,94vw);max-height:88vh;display:flex;flex-direction:column;'
    + 'background:#fff;border-radius:6px;box-shadow:0 12px 48px rgba(0,0,0,.28);overflow:hidden;}'
    + '.w-gcd-head{padding:12px 16px;border-bottom:1px solid #e6ebf2;background:#f7f9fc;'
    + 'display:flex;align-items:center;justify-content:space-between;}'
    + '.w-gcd-title{font-size:14px;font-weight:600;color:#25374b;}'
    + '.w-gcd-x{cursor:pointer;color:#8a97a6;font-size:18px;line-height:1;padding:0 4px;}'
    + '.w-gcd-x:hover{color:#1a73c8;}'
    + '.w-gcd-body{flex:1;overflow:auto;padding:0;}'
    + '.w-gcd-table{width:100%;border-collapse:collapse;font-size:12px;}'
    + '.w-gcd-table th,.w-gcd-table td{border:1px solid #e6ebf2;padding:7px 9px;text-align:left;'
    + 'color:#3a4a5c;white-space:nowrap;}'
    + '.w-gcd-table thead th{position:sticky;top:0;background:#eef4fb;color:#2a3a4c;font-weight:600;z-index:1;}'
    + '.w-gcd-table tbody tr:nth-child(even){background:#fafbfd;}'
    + '.w-gcd-table tbody tr:hover{background:#f0f6fd;}'
    + '.w-gcd-idx{width:52px;text-align:center!important;color:#8a97a6;}'
    + '.w-gcd-field{font-family:Consolas,Monaco,monospace;color:#365;}'
    + '.w-gcd-w{width:96px;text-align:center!important;}'
    + '.w-gcd-num{width:96px;text-align:center!important;}'
    + '.w-gcd-chk{width:70px;text-align:center!important;}'
    + '.w-gcd-chk input{width:16px;height:16px;cursor:pointer;accent-color:#1a73c8;}'
    + '.w-gcd-foot{padding:12px 16px;border-top:1px solid #e6ebf2;background:#f7f9fc;'
    + 'display:flex;justify-content:flex-end;gap:10px;}'
    + '.w-gcd-btn{min-width:76px;padding:7px 18px;border-radius:4px;border:1px solid #c7d2e0;'
    + 'background:#fff;color:#3a4a5c;font-size:13px;cursor:pointer;}'
    + '.w-gcd-btn:hover{border-color:#1a73c8;color:#1a73c8;}'
    + '.w-gcd-btn.w-gcd-ok{background:#1a73c8;border-color:#1a73c8;color:#fff;}'
    + '.w-gcd-btn.w-gcd-ok:hover{background:#1565b0;}'
    + '.w-gcd-tip{padding:8px 16px;color:#8a97a6;font-size:12px;background:#fff;}';

  function injectStyle() {
    Wb.injectStyle(CSS_ID, CSS);
  }

  /** 递归收集所有列（含分组列的子列），返回叶子列数组 */
  function leafColumns(cols, out) {
    out = out || [];
    (cols || []).forEach(function (c) {
      if (!c) return;
      if (c.items && c.items.length) leafColumns(c.items, out);
      else out.push(c);
    });
    return out;
  }

  /**
   * 打开列配置弹窗
   * @param {Wb.Grid} grid 目标表格组件
   */
  function open(grid) {
    if (!grid) return;
    injectStyle();

    var cols = leafColumns(grid.columns);
    // 过滤掉纯占位列（无标题、无字段名、非行号列），避免空行
    cols = cols.filter(function (c) {
      return c.menuText || c.text || c.fieldName || c.rowNum;
    });
    if (!cols.length) return;

    var mask = document.createElement('div');
    mask.className = 'w-gcd-mask';
    var win = document.createElement('div');
    win.className = 'w-gcd-win';

    var head = document.createElement('div');
    head.className = 'w-gcd-head';
    head.innerHTML = '<span class="w-gcd-title">网格信息 · 列显示设置</span><span class="w-gcd-x" title="关闭">×</span>';
    win.appendChild(head);

    var body = document.createElement('div');
    body.className = 'w-gcd-body';
    var table = document.createElement('table');
    table.className = 'w-gcd-table';
    var thead = document.createElement('thead');
    thead.innerHTML = '<tr>'
      + '<th class="w-gcd-idx">序号</th>'
      + '<th>字段名称</th>'
      + '<th>标题</th>'
      + '<th class="w-gcd-w">设定宽度</th>'
      + '<th class="w-gcd-num">现有宽度</th>'
      + '<th class="w-gcd-chk">显示</th>'
      + '</tr>';
    table.appendChild(thead);
    var tbody = document.createElement('tbody');

    cols.forEach(function (col, i) {
      var tr = document.createElement('tr');
      var field = col.fieldName || (col.rowNum ? '(行号)' : (col.cid || ''));
      var title = col.menuText || col.text || (col.rowNum ? '序号' : '');
      var width = (col.width == null ? '' : col.width);
      // 现有宽度：优先读列头单元格实际渲染宽度
      var realW = '';
      try {
        var headCells = grid.el && grid.el.querySelectorAll('th');
        if (headCells && headCells[i]) realW = headCells[i].offsetWidth || '';
      } catch (e) {}

      tr.innerHTML = '<td class="w-gcd-idx">' + (i + 1) + '</td>'
        + '<td class="w-gcd-field"></td>'
        + '<td class="w-gcd-text"></td>'
        + '<td class="w-gcd-w"></td>'
        + '<td class="w-gcd-num"></td>'
        + '<td class="w-gcd-chk"><input type="checkbox"/></td>';
      // 用 textContent 赋值，避免字段名/标题里的特殊字符破坏 HTML
      tr.children[1].textContent = field;
      tr.children[2].textContent = title;
      tr.children[3].textContent = String(width);
      tr.children[4].textContent = realW ? String(realW) + 'px' : '';
      var cb = tr.children[5].querySelector('input');
      cb.checked = col.visible !== false;   // 默认可见
      cb.setAttribute('data-idx', String(i));
      tbody.appendChild(tr);
    });
    table.appendChild(tbody);
    body.appendChild(table);
    win.appendChild(body);

    var tip = document.createElement('div');
    tip.className = 'w-gcd-tip';
    tip.textContent = '取消勾选后点「确定」即可隐藏对应列；列宽在表格列头拖拽调整。';
    win.appendChild(tip);

    var foot = document.createElement('div');
    foot.className = 'w-gcd-foot';
    foot.innerHTML = '<button type="button" class="w-gcd-btn w-gcd-ok">确定</button>'
      + '<button type="button" class="w-gcd-btn w-gcd-cancel">关闭</button>';
    win.appendChild(foot);

    mask.appendChild(win);
    document.body.appendChild(mask);

    function close() {
      if (mask.parentNode) mask.parentNode.removeChild(mask);
    }
    function apply() {
      var boxes = tbody.querySelectorAll('input[type=checkbox]');
      for (var i = 0; i < boxes.length; i++) {
        var col = cols[parseInt(boxes[i].getAttribute('data-idx'), 10)];
        if (col && col.visible !== boxes[i].checked) col.visible = boxes[i].checked;
      }
      close();
    }

    head.querySelector('.w-gcd-x').addEventListener('click', close);
    foot.querySelector('.w-gcd-cancel').addEventListener('click', close);
    foot.querySelector('.w-gcd-ok').addEventListener('click', apply);
    mask.addEventListener('click', function (e) { if (e.target === mask) close(); });
  }

  window.WbGridColumnsDialog = { open: open };
})();
