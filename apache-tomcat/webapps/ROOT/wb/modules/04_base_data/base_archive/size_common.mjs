/**
 * 鞋码公共服务端工具
 * ------------------------------------------------------------------
 * 供码制管理 / 材料档案等模块的 actions.xwl 通过 Wb.load 引入：
 *   let sizeUtil = Wb.load('wb/modules/04_base_data/base_archive/size_common.mjs');
 *   sizeUtil.selectTitles();        // 鞋码标题下拉数据源
 *   sizeUtil.selectCodesByTitle();  // 按标题取该行已勾鞋码串
 *
 * 路径从 webapp 根写起（与 finance_interface 引用 archive_server_common.mjs 的写法一致），
 * 各调用方不因目录层级不同写不同数量的 '../'。
 */
class SizeCommon {
  /**
   * 鞋码标题下拉数据源：取码制管理标题（wb_size_system.title），去重排序。
   * Params.query 存在时按关键字过滤，Wb.setLike 在此统一处理。
   */
  static selectTitles() {
    let sql = `select title from wb_size_system where title is not null and title <> ''`;
    if (Params.query) {
      Wb.setLike('query');
      sql += ` and title like {?query?}`;
    }
    sql += ` group by title order by title`;
    Wb.sendRowx(sql);
  }

  /**
   * 按标题取该配码行已勾选的鞋码，逗号分隔、按数值升序；只读取不写库。
   * 码制管理的参照码预览与材料档案的鞋码联动共用本实现，避免两处 SQL 分叉。
   */
  static selectCodesByTitle() {
    let title = String(Params.title == null ? '' : Params.title);
    let codes = '';
    Wb.sql({
      sql: `select group_concat(b.size_code order by cast(b.size_code as decimal(4,1)) separator ',') as codes
            from wb_size_system m
            join wb_size_bind b on b.main_sid = m.sid
            where m.title = {?title?}`,
      params: { title: title },
      fn(row) { codes = row.codes == null ? '' : String(row.codes); }
    });
    Wb.send({ codes: codes });
  }
}

export default SizeCommon;
