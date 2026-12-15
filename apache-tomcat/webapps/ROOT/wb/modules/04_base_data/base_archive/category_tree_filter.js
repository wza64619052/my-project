/**
 * 通用「分类树筛选」组件（XWL 原生 Wb.Tree 版）
 * ------------------------------------------------------------------
 * 替代旧的注入式 material_tree.js（往表格父容器塞 DOM + flex，
 * 引发分隔条拖不动、冻结列失效等布局冲突）。
 *
 * 用法（在 XWL 里放一个 Wb.Tree，cid 由配置指定）：
 *   Wb.load('@archive/category_tree_filter.js', () =>
 *     Wb.CategoryTreeFilter.install(app, {
 *       treeCid: 'categoryTree',   // Wb.Tree 的 cid
 *       xpath: xpath,              // 服务端 xpath
 *       verKey: 'wbMaterialCategoryVer'  // 分类变更版本号 localStorage key（可选）
 *     }));
 *
 * 服务端 xaction=selectCategoryTree 返回平铺行：
 *   { category_code, category_name, parent_code, parent_name, mat_count }
 * 本组件在前端构建成 Wb.Tree 需要的嵌套结构（子节点放 items，_expanded 控制展开）。
 *
 * 重要：数据由本组件自己构建后一次性赋给 tree.localData，
 * 不使用框架的 prepareData 钩子——该钩子在缓存/重载时会被反复调用，
 * 每次都往结果里塞一个「全部分类」根节点，导致树无限递归。
 */
(function () {
  'use strict';

  function safe(fn) { try { return fn(); } catch (e) { return undefined; } }

  /** 平铺行 -> 嵌套树节点（幂等：已构建过则原样返回） */
  function buildTree(rows) {
    var data = typeof rows === 'string' ? JSON.parse(rows) : (rows || []);
    if (!Wb.isArray(data)) data = [];
    // 防重入：若传进来的已经是构建好的树（首个节点带 _isAll 标记），直接返回，杜绝叠加
    if (data.length && (data[0]._isAll || data[0]._built)) return data;

    var map = {}, roots = [];
    data.forEach(function (r) {
      if (!r || !r.category_code) return;
      map[r.category_code] = {
        category_code: r.category_code,
        category_name: r.category_name,
        parent_code: r.parent_code || '',
        mat_count: Number(r.mat_count) || 0,
        items: []
      };
    });
    data.forEach(function (r) {
      if (!r || !r.category_code) return;
      var node = map[r.category_code];
      var p = r.parent_code && map[r.parent_code];
      if (p && p !== node) p.items.push(node);
      else roots.push(node);
    });

    // 预计算「自身+所有后代」分类名（父节点点击汇总筛选）+ 计数；默认全部展开
    function collect(node, depth) {
      if (depth > 32) return; // 防御性：异常环数据也不至于栈溢出
      var names = [node.category_name].filter(Boolean);
      node._allNames = names.slice();
      node._count = node.mat_count;
      (node.items || []).forEach(function (c) {
        collect(c, depth + 1);
        node._allNames = node._allNames.concat(c._allNames || []);
        node._count += c._count || 0;
      });
      node._expanded = true;
      node._leaf = !(node.items && node.items.length);
      // 用框架标准 text 字段显示「名称 (计数)」，不用自定义 render（避免未定义变量 el）
      node.text = node.category_name + ' (' + node._count + ')';
      node._built = true;
    }
    roots.forEach(function (r) { collect(r, 0); });

    // 根节点「全部分类」
    var all = {
      text: '全部分类', category_code: '__ALL__', _expanded: true, _leaf: true,
      _allNames: [], _count: 0, _isAll: true, _built: true
    };
    return [all].concat(roots);
  }

  function install(app, cfg) {
    if (!app || !cfg) return;
    var treeCid = cfg.treeCid || 'categoryTree';
    var xpath = cfg.xpath;
    var verKey = cfg.verKey || 'wbMaterialCategoryVer';
    var tree = app[treeCid];
    if (!tree) return;

    // 把树数据一次性构建好，直接赋给 localData，由框架 setData 渲染（不经过 prepareData）
    function loadData() {
      Wb.ajax({
        url: xpath + '/actions&xaction=selectCategoryTree',
        success: function (resp) {
          var rows = typeof resp === 'string' ? JSON.parse(resp) : resp;
          var data = buildTree(rows);
          tree.localData = data;
          tree.load();
          safe(function () {
            var first = tree.items && tree.items[0];
            if (first) tree.selection = first;
          });
        },
        failure: function () { /* 树加载失败不影响表格 */ }
      });
    }

    // 节点选中 -> 筛选表格
    tree.on('selectionchange', function () {
      var sel = tree.selection;
      if (!sel || !sel.data) return;
      var d = sel.data;
      if (d._isAll) {
        if (app.setCategory) app.setCategory('', []);
        return;
      }
      if ((d._count || 0) === 0) {
        if (Wb.error) Wb.error('「' + (d.category_name || '') + '」下暂无材料数据');
        return;
      }
      if (app.setCategory) app.setCategory(d.category_name, d._allNames || [d.category_name]);
    });

    // 分类表变更版本号：材料类别页保存后写版本号，本树检测变化自动刷新
    var ver = Wb.dataVer.get(verKey);
    var timer = setInterval(function () {
      if (!tree.el || !tree.el.isConnected) { clearInterval(timer); return; }
      var v = Wb.dataVer.get(verKey);
      if (v !== ver) { ver = v; loadData(); }
    }, 3000);

    // 等 tree 渲染就绪后再加载（组件脚本异步于 XWL 组件创建）
    Wb.whenReady(function () { return !!tree.el; }, loadData, 40, 150);

    app.categoryTreeFilter = { reload: loadData };
  }

  Wb.CategoryTreeFilter = { install: install, buildTree: buildTree };
})();
