/**
 * 会计科目表页面装配（复用基础档案通用 CRUD 组件）
 * 页面 initialize 里：Wb.SubjectPage.init(app, xpath)
 */
(function (root) {
  'use strict';
  var Wb = root.Wb;
  if (!Wb) return;

  function init(app, xpath) {
    // 通用 CRUD 组件在 base_archive 目录，用其绝对路径加载（不启用 contextFreeze，无 @archive 依赖）
    Wb.load('wb/modules/04_base_data/base_archive/archive_common.js', function () {
      Wb.CrudPage.install(app, {
        xpath: xpath,
        pageSize: -1, // 树形表格不分页，显示完整层级
        required: [['subject_code', '科目编码'], ['subject_name', '科目名称'],
                   ['subject_type', '科目类别'], ['balance_dir', '余额方向']],
        addDefaults: { status: '启用', is_leaf: '1' },
        dialogEdit: true,
        failureMap: { subject_code: '科目编码重复，请更换' },
        searchBoxes: [
          { cid: 'searchKey', fields: ['subject_code', 'subject_name'] },
          { cid: 'searchType', fields: ['subject_type'] }
        ],
        searchDelay: 300
      });
    });
  }

  Wb.apply(Wb, { SubjectPage: { init: init } });
})(typeof window !== 'undefined' ? window : this);
