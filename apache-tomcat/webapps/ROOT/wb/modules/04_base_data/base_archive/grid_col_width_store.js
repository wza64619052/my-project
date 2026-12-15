/**
 * grid_col_width_store.js - 表格列状态自动保存到数据库（按登录用户隔离）
 * ------------------------------------------------------------------
 * 依赖：对应表格的 XWL 需配置 stateId（服务端据此注入该用户的 stateData 做恢复）。
 *
 * 说明：
 * - 恢复：完全由框架原生机制完成（服务端把 state.<stateId> 注入 stateData，
 *   columns 加载时 mergeColumns 还原列顺序/宽度/冻结/显示状态），无需本文件介入。
 * - 保存：框架原生只在手动点「保存状态」时调 saveColumns；这里改为每次操作后自动保存——
 *   列宽拖动结束、列拖放（顺序）结束、冻结切换后自动调 grid.saveColumns()，
 *   经 set-resource 写入数据库，按当前登录用户隔离（框架内部处理 userid）。
 *
 * 用法：
 *   Wb.load('@archive/grid_col_width_store.js', () => {
 *     Wb.ColWidthStore.install(grid);
 *   });
 */
(function () {
  'use strict';

  function install(grid) {
    if (!grid || !grid.stateId) return;          // 没有 stateId 则原生机制不生效，不安装
    if (grid._colStateAutoSave) return;
    grid._colStateAutoSave = true;

    function persist() {
      // 防抖：同一批操作合并到一次写库，避免拖动/拖放连续触发多次请求
      if (persist._timer) clearTimeout(persist._timer);
      persist._timer = setTimeout(function () {
        persist._timer = null;
        try { grid.saveColumns(); } catch (e) {}
      }, 300);
    }

    // 列宽拖动结束 -> 保存（保留原 mouseup 逻辑）
    var origUp = grid.onColsDocMouseUp;
    grid.onColsDocMouseUp = function (e) {
      try { if (origUp) origUp.call(this, e); } finally { persist(); }
    };

    if (grid.on) {
      // 列拖放（顺序改变）结束 -> 保存
      grid.on('columndrop', persist);
    }

    // 供「冻结此列」菜单点击后调用
    grid.saveColState = persist;
  }

  Wb.ColWidthStore = { install: install };
})();
