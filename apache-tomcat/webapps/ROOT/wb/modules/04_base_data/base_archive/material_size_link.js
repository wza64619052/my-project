/**
 * 材料档案 - 鞋码下拉联动下方表格
 *
 * 行为：
 *   1. 弹窗下方表格常驻显示（表头「鞋码」居中）；未选鞋码时为空表格；
 *   2. 选中「鞋码」下拉（码制管理标题）后，请求该标题在码制管理中已勾选的鞋码，
 *      横向列出；每个数字下方放一个勾选按钮；
 *   3. 用户勾选后点「确定」，勾选状态写入隐藏字段 size_checked，随弹窗一起保存；
 *   4. 重新打开（编辑/详情）时用 size_checked 回填勾选状态。
 *
 * 加载入口：material_archive.xwl 的 initialize 里 Wb.load('@archive/material_size_link.js', ...)
 */
(function () {
  'use strict';

  var installed = false;

  function install(app, xpath) {
    if (!app || installed) return;
    installed = true;

    var win = app.editWin;
    var sel = app.size_title;
    var hidden = app.size_checked;
    var panel = app.sizeTablePanel;
    if (!win || !sel || !panel || !hidden) return; // 控件缺失则静默降级，不影响 CRUD

    // 把鞋码串解析为数字数组（只保留合法数字，去重保序）
    function parseList(str) {
      var out = [], seen = {};
      String(str == null ? '' : str).split(',').forEach(function (v) {
        var s = String(v).trim();
        if (/^\d+(\.\d+)?$/.test(s) && !seen[s]) { seen[s] = 1; out.push(s); }
      });
      return out;
    }

    function setTableHtml(html) {
      try {
        var host = panel.bodyEl || panel.el;
        if (host) host.innerHTML = html;
      } catch (e) {}
    }

    // 渲染表格：表头「鞋码」居中；第1行数字，第2行每个数字下方的勾选按钮
    function render(codes, checkedArr) {
      var nums = parseList(codes);
      var checkedMap = {};
      (checkedArr || []).forEach(function (c) { checkedMap[c] = true; });

      var span = nums.length || 1;
      // 样式统一走 theme.css 的 .material-size-table，本处只拼结构与数据
      var head = '<thead><tr><th colspan="' + span + '">鞋码</th></tr></thead>';
      var numRow = '', chkRow = '';
      nums.forEach(function (c) {
        numRow += '<td>' + c + '</td>';
        chkRow += '<td><input type="checkbox" data-size="' + c + '"' +
          (checkedMap[c] ? ' checked' : '') + '></td>';
      });
      if (!nums.length) {
        numRow = '<td class="material-size-empty"></td>';
        chkRow = '<td class="material-size-empty"></td>';
      }
      setTableHtml('<table class="material-size-table">' + head +
        '<tbody><tr>' + numRow + '</tr><tr>' + chkRow + '</tr></tbody></table>');
    }

    // 勾选按钮变化：收集勾中数字写入隐藏字段（随「确定」保存）
    function collectChecked() {
      var picked = [];
      var host = panel.bodyEl || panel.el;
      if (host) {
        var boxes = host.querySelectorAll('input[type="checkbox"][data-size]');
        for (var i = 0; i < boxes.length; i++) {
          if (boxes[i].checked) picked.push(boxes[i].getAttribute('data-size'));
        }
      }
      hidden.value = picked.join(',');
    }
    (function bindChange() {
      var host = panel.bodyEl || panel.el;
      if (host) host.addEventListener('change', function (e) {
        if (e && e.target && e.target.tagName === 'INPUT' && e.target.type === 'checkbox') collectChecked();
      });
    })();

    function refresh() {
      var title = sel.value;
      title = String(title == null ? '' : title).trim();
      var savedChecked = parseList(hidden.value);
      if (!title) {
        hidden.value = '';
        render('', []);
        return;
      }
      Wb.ajax({
        url: xpath + '/actions&xaction=selectSizeCodesByTitle',
        params: { title: title },
        json: true,
        success: function (resp) {
          var codes = parseList(resp && resp.codes != null ? resp.codes : '');
          // 只保留仍属于当前标题候选的勾选项，切标题后旧勾选自动失效
          var valid = savedChecked.filter(function (c) { return codes.indexOf(c) >= 0; });
          hidden.value = valid.join(',');
          render(codes, valid);
        },
        failure: function () { render('', []); }
      });
    }

    sel.on('change', refresh);
    win.on('show', refresh);

    Wb.MaterialSizeLink = { install: install, refresh: refresh };
  }

  Wb.MaterialSizeLink = { install: install };
})();
