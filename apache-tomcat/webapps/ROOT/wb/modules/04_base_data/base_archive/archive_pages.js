/**
 * 档案页面配置注册脚本
 *
 * 每个档案页的 XWL initialize 只需一行：
 *   Wb.load('@archive/archive_pages.js', () => Wb.ArchivePages.init(app, '页面名', xpath));
 *
 * 新增档案页：在下方 PAGES 注册表里加一项即可，不用再改 XWL。
 */
(function () {
  'use strict';

  // 页面配置注册表
  const PAGES = {
    supplier_archive: {
      pageSize: 20,
      searchBoxes: [
        { cid: 'searchName', fields: ['supplier_name'] },
        { cid: 'searchCode', fields: ['supplier_code'] }
      ],
      required: [['supplier_code', '供应商编号'], ['supplier_name', '供应商名称'], ['category', '供应商分类']],
      addDefaults: { status: '启用' },
      failureMap: { supplier_code: '供应商编号重复，请修改后重试' },
      dialogEdit: true,
      contextFreeze: true,
      detailView: true
    },
    material_archive: {
      pageSize: 20,
      // 搜索框配置：cid=控件id=参数名，fields=服务端匹配的字段
      searchBoxes: [
        { cid: 'searchName', fields: ['material_name'] },
        { cid: 'searchCode', fields: ['material_code'] }
      ],
      required: [['material_code', '材料编码'], ['material_name', '材料名称'], ['category', '材料类别'], ['unit', '单位']],
      addDefaults: { status: '启用' },
      failureMap: { material_code: '材料编码重复，请修改后重试' },
      dialogEdit: true,
      contextFreeze: true,
      detailView: true,
      // 左侧分类树筛选组件（XWL 原生 Wb.Tree，cid=categoryTree）
      categoryTree: { treeCid: 'categoryTree', verKey: 'wbMaterialCategoryVer' }
    },
    sample_archive: {
      pageSize: 20,
      // 搜索框：样版编号 / 样版名称+客户
      searchBoxes: [
        { cid: 'searchNo', fields: ['sample_no'] },
        { cid: 'searchName', fields: ['sample_name', 'customer'] }
      ],
      required: [['sample_no', '样版编号'], ['sample_name', '样版名称']],
      addDefaults: { status: '开发中' },
      failureMap: { sample_no: '样版编号重复，请修改后重试' },
      dialogEdit: true,
      contextFreeze: true
    },
    material_category: {
      pageSize: 20,
      // 右键菜单：冻结此列 / 网格信息 / 复制列名
      contextFreeze: true,
      searchBoxes: [
        { cid: 'searchName', fields: ['category_name'] },
        { cid: 'searchCode', fields: ['category_code'] }
      ],
      required: [['category_code', '类别编号'], ['category_name', '类别名称']],
      addDefaults: { status: '启用' },
      failureMap: {
        CATEGORY_CODE_REQUIRED: '类别编号未填写，请先填写完成再保存',
        CATEGORY_NAME_REQUIRED: '类别名称未填写，请先填写完成再保存',
        category_code: '类别编号重复，请修改后重试'
      },
      // 分类增删改后写版本号，材料档案页的树检测到变化会自动刷新
      onSaved() {
        Wb.dataVer.set('wbMaterialCategoryVer', String(Date.now()));
      }
    }
  };

  // 同步占位方法，避免公共组件加载前按钮表达式取到 undefined
  function placeholders(app) {
    Wb.apply(app, {
      onChange() { if (app.saveBtn) app.saveBtn.disabled = false; },
      reload() {}, query() {}, save() {}, add() {}, edit() {}, del() {}, deleteChecked() {}, beforeLoad() { return true; }
    });
  }

  // 材料类别：预加载 类别名称 -> 编号 映射，供上级类别下拉联动使用
  function loadParentMap(app, xpath) {
    Wb.ajax({
      url: xpath + '/actions&xaction=selectParent',
      success(resp) {
        try {
          const rows = typeof resp === 'string' ? JSON.parse(resp) : resp;
          (rows || []).forEach(r => { app.parentMap[r.category_name] = r.category_code; });
        } catch (e) {}
      }
    });
  }

  function init(app, page, xpath) {
    if (page === 'material_category') {
      app.parentMap = {};
    }
    placeholders(app);
    const cfg = PAGES[page] || {};
    Wb.load('@archive/archive_common.js', () => {
      Wb.CrudPage.install(app, Object.assign({ xpath: xpath }, cfg));
      if (page === 'material_category') {
        loadParentMap(app, xpath);
      }
    });
    // 左侧分类树筛选：配置驱动加载通用组件（替代旧的注入式 material_tree.js）
    if (cfg.categoryTree) {
      Wb.load('@archive/category_tree_filter.js', () => {
        if (Wb.CategoryTreeFilter)
          Wb.CategoryTreeFilter.install(app, Object.assign({ xpath: xpath }, cfg.categoryTree));
      });
    }
  }

  Wb.ArchivePages = { init: init, pages: PAGES };
})();
