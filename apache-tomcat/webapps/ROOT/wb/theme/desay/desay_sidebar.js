/* ============================================================
   德赛侧边栏：字号/样式强制注入（不依赖 CSS 文件加载，不依赖主题 class）
   ------------------------------------------------------------
   实测：body 无任何 class、字号来自 body inline style；侧边栏文字是
   div.w-text（层级 .w-ts-menu ... .w-item-content .w-text），计算字号
   继承 body=14px。之前 CSS 因 Wb.load 把 .css 当脚本加载、且选择器前缀
   .w-home.w-dark-home 不匹配 body，全部失效。这里直接用 JS 注入 <style>
   与内联字号，100% 命中。
   ============================================================ */
(function () {
  if (window.__desaySidebarInit) return;
  window.__desaySidebarInit = true;

  var CSS = ''
    /* 侧边栏整体拉窄（父级树容器 + 菜单容器，用 !important 覆盖内联宽度） */
    + '.w-home > .w-body > .w-tree,.w-dark-home > .w-body > .w-tree,.w-ts-menu{'
    + 'width:11em!important;min-width:11em!important;}'
    + '.w-ts-menu .w-item-content .w-text{'
    + 'font-family:"Microsoft YaHei","PingFang SC","Helvetica Neue",Arial,sans-serif!important;'
    + 'font-size:12px!important;line-height:18px!important;}'
    + '.w-ts-menu .w-item-content .w-icon{font-size:18px!important;}'
    + '.w-ts-menu .w-item-content .w-expander{font-size:11px!important;}'
    /* 三级浮层：宽度随最长菜单名自适应 + 左右留白，字号同步一级(12px) */
    + '.desay-l3-layer{width:auto!important;min-width:88px!important;max-width:240px!important;}'
    + '.desay-l3-layer > div{padding:6px 10px!important;font-size:12px!important;white-space:nowrap!important;}'
    + '.desay-l3-layer > div > span:first-child{font-size:9px!important;margin-right:6px!important;}';

  function injectStyle() {
    Wb.injectStyle('desay-sidebar-style', CSS);
  }

  function applyInline() {
    document.querySelectorAll('.w-ts-menu .w-item-content .w-text').forEach(function (t) {
      if (t.__desayApplied) return;
      t.__desayApplied = true;
      t.style.setProperty('font-size', '12px', 'important');
      t.style.setProperty('font-family', '"Microsoft YaHei","PingFang SC",Arial,sans-serif', 'important');
    });
  }

  function apply() { injectStyle(); applyInline(); }

  apply();
  window.addEventListener('load', apply);
  if (window.MutationObserver) {
    try {
      new MutationObserver(apply).observe(document.body, { childList: true, subtree: true });
    } catch (e) {}
  }
})();
