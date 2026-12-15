DESAY 主题包
============================================================
本目录集中存放 DESAY 定制的全部界面资源，与框架原生文件解耦。
迁移到其它 WebBuilder 实例：整个 wb/theme/desay/ 目录拷过去，
按下方"驱动配置"改 3 处引用即可，无需逐个找散落文件。

【文件清单】
  theme.css         全站配色 + 搜索放大镜 + 侧栏特效（3合1）
  login-skin.css    登录页皮肤（渐变背景/毛玻璃卡片）
  login_skin.js     登录页皮肤逻辑 + 昼夜切换
  desay_sidebar.js  首页侧栏三级菜单行为
  desay_topbar.js   首页顶栏（版本徽章/环境标识/logo）
  desay-logo.png    DESAY logo 图片

【驱动配置】（3处，决定主题是否生效）
  1. wb/system/config.json
     sys.app.links.value = ["wb/theme/desay/theme.css"]
     -> 这一行是主题总开关：删掉数组内容 = 关闭全站配色/放大镜/侧栏特效
  2. wb/js/wb-client.js
     Wb.aliases 里的 '@theme': 'wb/theme/desay/'
     -> 主题包路径别名，所有 Wb.load('@theme/...') 都靠它解析
  3. 页面加载点（已在各页面改好指向 @theme，通常无需再动）
     - wb/modules/sys/portal/home.xwl        侧栏/顶栏 JS
     - wb/modules/sys/session/login.xwl      登录皮肤
     - wb/modules/sys/portal/index.xwl       登录皮肤（同步防闪屏 + 兜底）
     - 对应的 *.min.xwl 压缩版也已同步

【一键关闭主题 / 还原纯净版】
  把 config.json 的 sys.app.links.value 改为 []，重启 Tomcat 即可。
  这样全站 DESAY 配色消失；登录皮肤和首页侧栏/顶栏 JS 仍会加载
  （它们由页面 Wb.load 驱动，不走 sys.app.links）。若要连这些也关，
  把 home.xwl / login.xwl / index.xwl 里 @theme 开头的 Wb.load 删掉。

【为啥登录皮肤不放进 theme.css】
  登录皮肤用同步 XHR 读文件内容再注入 <style>，用于首屏防闪屏，
  必须独立成文件、独立于 theme.css 的加载时机，否则会闪一下白屏。
