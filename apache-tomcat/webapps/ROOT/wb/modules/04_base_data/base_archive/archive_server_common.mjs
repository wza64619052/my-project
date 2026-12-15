/**
 * 基础档案页服务端公共工具
 * ------------------------------------------------------------------
 * 供各档案模块的 actions.xwl 通过 Wb.load 引入：
 *   let util = Wb.load('../archive_server_common.mjs');
 *   let conds = util.buildSearchConds(allowedFields);
 *
 * 说明：路径相对调用方（各 actions.xwl 所在模块目录），
 * 本文件放在 base_archive/ 下，故子模块用 '../' 引用。
 */
class ArchiveServerCommon {
  /**
   * 依据前端下发的 __searchFields 生成 where 条件。
   * 多搜索框之间 AND，单框内多字段 OR；字段名按白名单过滤防注入。
   *
   * 前端配置格式（arguments.__searchFields，JSON 字符串）：
   *   { searchName: ['material_name'], searchCode: ['material_code'] }
   *
   * @param {String[]} allowed 本表允许的字段名白名单
   * @return {String[]} where 条件数组（已为空值过滤）
   */
  static buildSearchConds(allowed) {
    let conds = [];
    let map = {};
    try { map = JSON.parse(Params.__searchFields || '{}'); } catch (e) {}
    Object.keys(map).forEach(param => {
      if (!Params[param]) return;                       // 空值不参与
      Wb.setLike(param);                                // 值包装成 %xxx%
      let fields = (map[param] || []).filter(f => allowed.indexOf(f) >= 0);
      if (fields.length)
        conds.push('(' + fields.map(f => `${f} like {?${param}?}`).join(' or ') + ')');
    });
    return conds;
  }

  /**
   * 分类名 → 材料表 category 值 的同义词映射。
   * 业务背景：分类表(category_name)存标准全称，材料表(category)存简称，
   * 两套值对不上导致按分类筛选恒为 0。在此集中登记对应关系，便于维护。
   * 未登记的分类按原名做双向包含匹配。
   */
  static categoryAliases() {
    return {
      '五金配件': ['五金'],
      '鞋底材料': ['鞋底'],
      '辅助材料': ['辅料'],
      '鞋面材料': ['布料']
      // 包装材料：材料表暂无对应类别，无需别名
    };
  }

  /** 请求内自增序号，避免多次构造条件时占位符重名 */
  static _seq() {
    ArchiveServerCommon.__n = (ArchiveServerCommon.__n || 0) + 1;
    return ArchiveServerCommon.__n;
  }

  /**
   * 把一组分类名展开成匹配关键词（原名 + 配置的同义词），去重。
   * @param {String[]} names 分类名数组（父分类可传自身+所有后代）
   * @return {String[]} 关键词数组
   */
  static expandCategoryKeywords(names) {
    let aliases = ArchiveServerCommon.categoryAliases();
    let kws = [];
    (names || []).forEach(n => {
      if (!n) return;
      kws.push(String(n));
      (aliases[n] || []).forEach(a => kws.push(String(a)));
    });
    let seen = {}, out = [];
    kws.forEach(k => {
      let t = k.trim();
      if (t && !seen[t]) { seen[t] = true; out.push(t); }
    });
    return out;
  }

  /**
   * 依据分类名数组生成 category 字段的 where 条件（OR 匹配）。
   * 每个关键词双向包含：材料类别 like %关键词%，或 关键词 like %材料类别%。
   * @param {String[]} names 分类名数组
   * @return {String|null} where 条件；无有效关键词时返回 null
   */
  static buildCategoryCond(names) {
    let kws = ArchiveServerCommon.expandCategoryKeywords(names);
    if (!kws.length) return null;
    let parts = [];
    kws.forEach(kw => {
      let n = ArchiveServerCommon._seq();
      let likeKey = '__catLike' + n;   // category like %关键词%
      let rawKey = '__catRaw' + n;     // 关键词 like %category%
      Params[likeKey] = kw;
      Params[rawKey] = kw;
      Wb.setLike(likeKey);
      parts.push(`(category like {?${likeKey}?} or {?${rawKey}?} like concat('%', category, '%'))`);
    });
    return parts.length ? '(' + parts.join(' or ') + ')' : null;
  }

  /**
   * 统计某分类名在材料表中命中的记录数（与 buildCategoryCond 同规则）。
   * @param {String} name 分类名
   * @param {String} table 材料表名
   * @return {Number} 命中条数
   */
  static categoryHitCount(name, table) {
    let cond = ArchiveServerCommon.buildCategoryCond([name]);
    if (!cond) return 0;
    let rows = Wb.getRows(`select count(*) as c from ${table} where ${cond}`);
    return rows && rows.length ? (rows[0].c || 0) : 0;
  }

  /**
   * 通用增删改：给各档案页 actions.xwl 复用 add/edit/del 三件套。
   * save（批量编辑）因各页字段与校验不同，仍由各页自定义。
   *
   * @param {String} table 表名
   * @param {Object} opts 选项
   *   - fields   {String[]} add/edit 允许写入的字段白名单（可选，不传则用 Params 全字段）
   *   - editArr  {Boolean}  edit 时 update 是否包成数组（默认 true，框架两种都支持）
   * @return {Object} { add(), edit(), del() }
   */
  static crud(table, opts) {
    opts = opts || {};
    let pick = (src) => {
      let o = {};
      (opts.fields || Object.keys(src)).forEach(f => {
        if (src[f] !== undefined && src[f] !== null) o[f] = src[f];
      });
      return o;
    };
    return {
      add() {
        let rec = { sid: Params.sid || Wb.getId() };
        Wb.set(rec);
        Wb.sync({ tableName: table, insert: Object.assign(rec, pick(Params)) });
        Wb.send(rec);
      },
      edit() {
        let update = pick(Params);
        delete update.checked;
        if (update.sid === undefined) update.sid = Params.sid;
        Wb.sync({ tableName: table, update: opts.editArr === false ? update : [update] });
      },
      del() {
        let del = Wb.getObject('del');
        if (Wb.likeArray(del)) del = del.filter(r => r && r.sid);
        if (!del || (Wb.likeArray(del) && !del.length)) return;
        Wb.sync({ tableName: table, del });
      }
    };
  }
}

export default ArchiveServerCommon;
