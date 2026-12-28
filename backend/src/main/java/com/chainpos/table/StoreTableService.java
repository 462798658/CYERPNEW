package com.chainpos.table;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class StoreTableService {
    private static final Set<String> SCAN_MODES = Set.of("default", "scan", "self");
    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public StoreTableService(JdbcTemplate jdbc, IdGen idGen) {
        this.jdbc = jdbc;
        this.idGen = idGen;
    }

    private long resolveStore(Long requested) {
        long storeId = requested != null && requested > 0 ? requested : Ctx.currentStoreId();
        if (storeId <= 0) throw new BizException("请先选择门店");
        if (!Ctx.hasStore(storeId)) throw new BizException(403, "无权操作该门店");
        storeStatus(storeId);
        return storeId;
    }

    private int storeStatus(long storeId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT tenant_id, status FROM sys_store WHERE id = ? AND deleted_flag = 0", storeId);
        if (rows.isEmpty()) throw new BizException("门店不存在");
        long tenantId = SqlUtil.longOf(rows.get(0).get("tenant_id"));
        if (!Ctx.isPlatform() && tenantId != Ctx.tenantId()) throw new BizException(403, "无权操作该门店");
        return SqlUtil.intOf(rows.get(0).get("status"), 1);
    }

    private void assertWritable(long storeId) {
        if (storeStatus(storeId) != 1) throw new BizException("门店已停用，仅可查看");
    }

    public Map<String, Object> page(Long storeId, Long areaId, Long tableTypeId, Integer status, String keyword,
                                    String sortField, String sortOrder, int pageNum, int pageSize) {
        long sid = resolveStore(storeId);
        int size = Math.min(100, Math.max(5, pageSize));
        int num = Math.max(1, pageNum);
        StringBuilder where = new StringBuilder(
                " WHERE t.tenant_id = ? AND t.store_id = ? AND t.deleted_flag = 0");
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId(), sid));
        if (areaId != null && areaId > 0) {
            where.append(" AND t.area_id = ?");
            args.add(areaId);
        }
        if (tableTypeId != null && tableTypeId > 0) {
            where.append(" AND t.table_type_id = ?");
            args.add(tableTypeId);
        }
        if (status != null && status >= 0) {
            if (status == 1) {
                where.append(" AND t.status IN (1,2)");
            } else {
                where.append(" AND t.status = 0");
            }
        }
        String kw = keyword == null ? "" : keyword.trim();
        if (!kw.isEmpty()) {
            where.append(" AND (t.table_name LIKE ? OR t.table_code LIKE ?)");
            args.add("%" + kw + "%");
            args.add("%" + kw + "%");
        }
        String from = " FROM biz_table t"
                + " LEFT JOIN biz_area a ON a.id = t.area_id"
                + " LEFT JOIN biz_table_type tt ON tt.id = t.table_type_id"
                + " LEFT JOIN biz_surcharge sf ON sf.id = t.attach_fee_id";
        long total = jdbc.queryForObject("SELECT COUNT(*)" + from + where, Long.class, args.toArray());
        args.add(size);
        args.add((num - 1) * size);
        String orderColumn = switch (sortField == null ? "" : sortField) {
            case "tableCode" -> "t.table_code";
            case "tableName" -> "t.table_name";
            case "areaName" -> "a.area_name";
            case "tableTypeName" -> "tt.type_name";
            case "seatCount" -> "t.seat_count";
            case "status" -> "t.status";
            default -> "t.sort";
        };
        String direction = "desc".equalsIgnoreCase(sortOrder) ? "DESC" : "ASC";
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT t.*, a.area_name, a.status AS area_status, tt.type_name, sf.surcharge_name" + from + where
                        + " ORDER BY " + orderColumn + " " + direction + ", t.sort ASC, t.id ASC LIMIT ? OFFSET ?",
                args.toArray());
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> row : rows) records.add(view(row));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("records", records);
        out.put("pageNum", num);
        out.put("pageSize", size);
        out.put("storeStatus", storeStatus(sid));
        return out;
    }

    public Map<String, Object> detail(long id) {
        return view(load(id));
    }

    public String genCode(Long storeId) {
        long sid = resolveStore(storeId);
        Pattern pattern = Pattern.compile("^([A-Za-z]*)(\\d+)$");
        String prefix = "A";
        int width = 2;
        long max = 0;
        List<String> codes = jdbc.queryForList(
                "SELECT table_code FROM biz_table WHERE tenant_id = ? AND store_id = ? AND deleted_flag = 0",
                String.class, Ctx.tenantId(), sid);
        for (String code : codes) {
            Matcher m = pattern.matcher(code == null ? "" : code.trim());
            if (!m.matches()) continue;
            long value = Long.parseLong(m.group(2));
            if (value >= max) {
                max = value;
                prefix = m.group(1);
                width = m.group(2).length();
            }
        }
        return prefix + String.format("%0" + Math.max(2, width) + "d", max + 1);
    }

    public Map<String, Object> create(Map<String, Object> body) {
        long storeId = resolveStore(SqlUtil.longOf(body.get("storeId")));
        assertWritable(storeId);
        String code = checkCode(body.get("tableCode"), null, storeId);
        String name = checkName(body.get("tableName"));
        long areaId = checkArea(body.get("areaId"), storeId, true);
        int seatCount = checkSeats(body.get("seatCount"));
        int sortNo = sortNo(body.get("sortNo"), storeId);
        long tableTypeId = checkTableType(body.get("tableTypeId"));
        long attachFeeId = checkAttachFee(body.get("attachFeeId"), storeId);
        int acceptReserve = body.get("acceptReserve") == null ? 1
                : (SqlUtil.intOf(body.get("acceptReserve"), 1) == 0 ? 0 : 1);
        String scanMode = checkScanMode(body.get("scanOrderMode"));
        Overtime overtime = overtime(body);
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO biz_table (id, tenant_id, store_id, area_id, table_code, table_name, seat_count,
                    table_type, table_type_id, attach_fee_id, accept_reserve, scan_order_mode,
                    overtime_start_minutes, overtime_ahead_minutes, remind_times, remind_interval_minutes,
                    min_charge, status, sort, created_at, updated_at, deleted_flag)
                VALUES (?,?,?,?,?,?,?,1,?,?,?,?,?,?,?,?,0,1,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0)
                """, id, Ctx.tenantId(), storeId, areaId, code, name, seatCount, tableTypeId, attachFeeId,
                acceptReserve, scanMode, overtime.start(), overtime.ahead(), overtime.times(), overtime.interval(), sortNo);
        Map<String, Object> out = detail(id);
        if (overtime.incomplete()) out.put("overtimeWarning", "超时提醒参数不完整，保存后将不生效");
        return out;
    }

    public Map<String, Object> update(long id, Map<String, Object> body) {
        Map<String, Object> table = load(id);
        long storeId = SqlUtil.longOf(table.get("store_id"));
        assertWritable(storeId);
        String oldCode = SqlUtil.str(table.get("table_code"));
        long oldAreaId = SqlUtil.longOf(table.get("area_id"));
        String code = checkCode(body.get("tableCode"), id, storeId);
        String name = checkName(body.get("tableName"));
        long areaId = checkArea(body.get("areaId"), storeId, false);
        if (areaId != oldAreaId && hasActiveBusiness(id)) {
            throw new BizException("存在未结账订单，无法调整区域");
        }
        int seatCount = checkSeats(body.get("seatCount"));
        int sortNo = body.get("sortNo") == null || String.valueOf(body.get("sortNo")).isBlank()
                ? SqlUtil.intOf(table.get("sort"), 0) : sortNo(body.get("sortNo"), storeId);
        long tableTypeId = checkTableType(body.get("tableTypeId"));
        long attachFeeId = checkAttachFee(body.get("attachFeeId"), storeId);
        int acceptReserve = body.get("acceptReserve") == null
                ? SqlUtil.intOf(table.get("accept_reserve"), 1)
                : (SqlUtil.intOf(body.get("acceptReserve"), 1) == 0 ? 0 : 1);
        String scanMode = checkScanMode(body.get("scanOrderMode"));
        Overtime overtime = overtime(body);
        jdbc.update("""
                UPDATE biz_table SET table_code = ?, table_name = ?, area_id = ?, seat_count = ?, table_type_id = ?,
                    attach_fee_id = ?, accept_reserve = ?, scan_order_mode = ?, overtime_start_minutes = ?,
                    overtime_ahead_minutes = ?, remind_times = ?, remind_interval_minutes = ?, sort = ?,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND tenant_id = ? AND store_id = ?
                """, code, name, areaId, seatCount, tableTypeId, attachFeeId, acceptReserve, scanMode,
                overtime.start(), overtime.ahead(), overtime.times(), overtime.interval(), sortNo,
                id, Ctx.tenantId(), storeId);
        Map<String, Object> out = detail(id);
        if (!oldCode.equals(code)) out.put("codeChanged", true);
        if (overtime.incomplete()) out.put("overtimeWarning", "超时提醒参数不完整，保存后将不生效");
        return out;
    }

    public void updateStatus(long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) throw new BizException("状态值不正确");
        Map<String, Object> table = load(id);
        long storeId = SqlUtil.longOf(table.get("store_id"));
        assertWritable(storeId);
        if (status == 0) {
            if (hasActiveBusiness(id)) throw new BizException("存在未结账订单，无法停用");
        } else {
            long areaId = SqlUtil.longOf(table.get("area_id"));
            if (areaId > 0 && areaStatus(areaId, storeId) != 1) {
                throw new BizException("所属区域已停用，请先启用区域");
            }
        }
        jdbc.update("UPDATE biz_table SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?",
                status, id, Ctx.tenantId());
    }

    public void delete(long id) {
        Map<String, Object> table = load(id);
        long storeId = SqlUtil.longOf(table.get("store_id"));
        assertWritable(storeId);
        if (hasAnyOrder(id)) throw new BizException("该桌台存在订单记录，建议改为停用");
        jdbc.update("UPDATE biz_table SET deleted_flag = 1, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?",
                id, Ctx.tenantId());
    }

    public Map<String, Object> batchDelete(List<Long> ids) {
        List<Long> success = new ArrayList<>();
        List<Map<String, Object>> failures = new ArrayList<>();
        for (Long id : ids) {
            if (id == null || id <= 0) continue;
            String name = "";
            try {
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT table_name FROM biz_table WHERE id = ? AND tenant_id = ? AND deleted_flag = 0",
                        id, Ctx.tenantId());
                if (!rows.isEmpty()) name = SqlUtil.str(rows.get(0).get("table_name"));
                delete(id);
                success.add(id);
            } catch (BizException e) {
                Map<String, Object> fail = new LinkedHashMap<>();
                fail.put("id", String.valueOf(id));
                fail.put("tableName", name);
                fail.put("reason", e.getMessage());
                failures.add(fail);
            }
        }
        return batchResult(success, failures);
    }

    public Map<String, Object> batchCreate(Map<String, Object> body) {
        long storeId = resolveStore(SqlUtil.longOf(body.get("storeId")));
        assertWritable(storeId);
        long areaId = checkArea(body.get("areaId"), storeId, true);
        List<Map<String, Object>> items = new ArrayList<>();
        if (body.get("items") instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?> m) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    m.forEach((k, v) -> item.put(String.valueOf(k), v));
                    items.add(item);
                }
            }
        }
        if (items.isEmpty()) {
            String startCode = SqlUtil.str(body.get("startCode"));
            int count = SqlUtil.intOf(body.get("count"), 0);
            if (startCode.isBlank()) throw new BizException("请输入起始编码");
            if (count < 1 || count > 100) throw new BizException("批量数量需为 1-100");
            int seatCount = checkSeats(body.get("seatCount"));
            int sortStart = body.get("sortStart") == null ? 0 : SqlUtil.intOf(body.get("sortStart"), 0);
            List<String> codes = nextCodes(startCode, count);
            for (int i = 0; i < count; i++) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("tableCode", codes.get(i));
                item.put("tableName", codes.get(i));
                item.put("seatCount", seatCount);
                item.put("sortNo", sortStart > 0 ? sortStart + i : null);
                items.add(item);
            }
        }
        if (items.size() > 100) throw new BizException("单次最多新增 100 个桌台");
        long tableTypeId = checkTableType(body.get("tableTypeId"));
        List<Long> success = new ArrayList<>();
        List<Map<String, Object>> failures = new ArrayList<>();
        for (Map<String, Object> item : items) {
            String code = SqlUtil.str(item.get("tableCode")).trim();
            try {
                Map<String, Object> req = new LinkedHashMap<>();
                req.put("storeId", storeId);
                req.put("tableCode", code);
                req.put("tableName", item.get("tableName") == null || SqlUtil.str(item.get("tableName")).isBlank()
                        ? code : item.get("tableName"));
                req.put("areaId", areaId);
                req.put("seatCount", item.get("seatCount") == null ? body.get("seatCount") : item.get("seatCount"));
                req.put("sortNo", item.get("sortNo"));
                req.put("tableTypeId", item.get("tableTypeId") == null ? tableTypeId : item.get("tableTypeId"));
                req.put("attachFeeId", body.get("attachFeeId"));
                req.put("acceptReserve", body.get("acceptReserve"));
                req.put("scanOrderMode", body.get("scanOrderMode"));
                Map<String, Object> saved = create(req);
                success.add(SqlUtil.longOf(saved.get("id")));
            } catch (BizException e) {
                Map<String, Object> fail = new LinkedHashMap<>();
                fail.put("id", "");
                fail.put("tableCode", code);
                fail.put("tableName", SqlUtil.str(item.get("tableName")));
                fail.put("reason", e.getMessage());
                failures.add(fail);
            }
        }
        return batchResult(success, failures);
    }

    public Map<String, Object> batchUpdate(Map<String, Object> body) {
        long storeId = resolveStore(SqlUtil.longOf(body.get("storeId")));
        assertWritable(storeId);
        List<Long> ids = new ArrayList<>();
        if (body.get("ids") instanceof List<?> list) {
            for (Object o : list) {
                long id = SqlUtil.longOf(o);
                if (id > 0) ids.add(id);
            }
        }
        if (ids.isEmpty()) throw new BizException("请先勾选桌台");
        Long areaId = body.get("areaId") == null || SqlUtil.longOf(body.get("areaId")) <= 0
                ? null : SqlUtil.longOf(body.get("areaId"));
        if (areaId != null) checkArea(areaId, storeId, false);
        Long attachFeeId = body.containsKey("attachFeeId")
                ? checkAttachFee(body.get("attachFeeId"), storeId) : null;
        Integer acceptReserve = body.containsKey("acceptReserve")
                ? (SqlUtil.intOf(body.get("acceptReserve"), 1) == 0 ? 0 : 1) : null;
        String scanMode = body.containsKey("scanOrderMode") ? checkScanMode(body.get("scanOrderMode")) : null;
        Integer status = body.containsKey("status") ? SqlUtil.intOf(body.get("status"), 1) : null;
        if (status != null && status != 0 && status != 1) throw new BizException("状态值不正确");
        Overtime overtime = body.containsKey("overtimeStartMinutes") || body.containsKey("overtimeAheadMinutes")
                || body.containsKey("remindTimes") || body.containsKey("remindIntervalMinutes")
                ? overtime(body) : null;
        List<Long> success = new ArrayList<>();
        List<Map<String, Object>> failures = new ArrayList<>();
        for (Long id : ids) {
            String name = "";
            try {
                Map<String, Object> table = load(id);
                name = SqlUtil.str(table.get("table_name"));
                assertWritable(SqlUtil.longOf(table.get("store_id")));
                boolean changeArea = areaId != null && areaId != SqlUtil.longOf(table.get("area_id"));
                boolean disable = status != null && status == 0;
                if ((changeArea || disable) && hasActiveBusiness(id)) {
                    throw new BizException(changeArea ? "存在未结账订单，无法调整区域" : "存在未结账订单，无法停用");
                }
                StringBuilder sql = new StringBuilder("UPDATE biz_table SET updated_at = CURRENT_TIMESTAMP");
                List<Object> args = new ArrayList<>();
                if (areaId != null) { sql.append(", area_id = ?"); args.add(areaId); }
                if (attachFeeId != null) { sql.append(", attach_fee_id = ?"); args.add(attachFeeId); }
                if (acceptReserve != null) { sql.append(", accept_reserve = ?"); args.add(acceptReserve); }
                if (scanMode != null) { sql.append(", scan_order_mode = ?"); args.add(scanMode); }
                if (status != null) { sql.append(", status = ?"); args.add(status); }
                if (overtime != null) {
                    sql.append(", overtime_start_minutes = ?, overtime_ahead_minutes = ?, remind_times = ?, remind_interval_minutes = ?");
                    args.add(overtime.start());
                    args.add(overtime.ahead());
                    args.add(overtime.times());
                    args.add(overtime.interval());
                }
                sql.append(" WHERE id = ? AND tenant_id = ?");
                args.add(id);
                args.add(Ctx.tenantId());
                jdbc.update(sql.toString(), args.toArray());
                success.add(id);
            } catch (BizException e) {
                Map<String, Object> fail = new LinkedHashMap<>();
                fail.put("id", String.valueOf(id));
                fail.put("tableName", name);
                fail.put("reason", e.getMessage());
                failures.add(fail);
            }
        }
        return batchResult(success, failures);
    }

    public List<Map<String, Object>> areaTree(Long storeId) {
        long sid = resolveStore(storeId);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, area_name FROM biz_area
                WHERE tenant_id = ? AND store_id = ? AND status = 1 AND deleted_flag = 0 ORDER BY sort, id
                """, Ctx.tenantId(), sid);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", String.valueOf(SqlUtil.longOf(row.get("id"))));
            node.put("areaName", row.get("area_name"));
            out.add(node);
        }
        return out;
    }

    public List<Map<String, Object>> tableTypes() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, type_name FROM biz_table_type
                WHERE tenant_id = ? AND status = 1 AND deleted_flag = 0 ORDER BY sort, id
                """, Ctx.tenantId());
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", String.valueOf(SqlUtil.longOf(row.get("id"))));
            node.put("typeName", row.get("type_name"));
            out.add(node);
        }
        return out;
    }

    public Map<String, Object> createTableType(Map<String, Object> body) {
        String name = SqlUtil.str(body.get("typeName")).trim();
        if (name.isEmpty()) throw new BizException("请输入餐桌类型名称");
        if (name.length() < 2 || name.length() > 20) throw new BizException("餐桌类型名称长度需为 2-20 个字");
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM biz_table_type
                WHERE tenant_id = ? AND type_name = ? AND deleted_flag = 0
                """, Long.class, Ctx.tenantId(), name);
        if (count != null && count > 0) throw new BizException("该餐桌类型已存在");
        Long max = jdbc.queryForObject("""
                SELECT COALESCE(MAX(sort), 0) FROM biz_table_type WHERE tenant_id = ? AND deleted_flag = 0
                """, Long.class, Ctx.tenantId());
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO biz_table_type (id, tenant_id, type_name, sort, status, created_at, deleted_flag)
                VALUES (?,?,?,?,1,CURRENT_TIMESTAMP,0)
                """, id, Ctx.tenantId(), name, (max == null ? 0 : max) + 1);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", String.valueOf(id));
        out.put("typeName", name);
        return out;
    }

    public List<Map<String, Object>> attachFees(Long storeId) {
        long sid = resolveStore(storeId);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, surcharge_name FROM biz_surcharge
                WHERE tenant_id = ? AND (store_id = 0 OR store_id = ?) AND status = 1 AND deleted_flag = 0
                ORDER BY id
                """, Ctx.tenantId(), sid);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", String.valueOf(SqlUtil.longOf(row.get("id"))));
            node.put("feeName", row.get("surcharge_name"));
            out.add(node);
        }
        return out;
    }

    public byte[] qrcode(long id, int size) {
        Map<String, Object> table = load(id);
        String content = "{\"storeId\":" + SqlUtil.longOf(table.get("store_id"))
                + ",\"tableCode\":\"" + SqlUtil.str(table.get("table_code")) + "\"}";
        return png(content, size);
    }

    public byte[] qrcodeZip(long storeId, List<Long> ids) {
        long sid = resolveStore(storeId);
        if (ids.isEmpty()) throw new BizException("请先勾选要下载的桌台");
        String storeName = "";
        List<Map<String, Object>> stores = jdbc.queryForList(
                "SELECT store_name FROM sys_store WHERE id = ?", sid);
        if (!stores.isEmpty()) storeName = SqlUtil.str(stores.get(0).get("store_name"));
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Long id : ids) {
                Map<String, Object> table = load(id);
                if (SqlUtil.longOf(table.get("store_id")) != sid) continue;
                String entryName = String.join("_", storeName, SqlUtil.str(table.get("table_name")),
                        SqlUtil.str(table.get("table_code"))) + ".png";
                zip.putNextEntry(new ZipEntry(entryName.replaceAll("[\\\\/:*?\"<>|]", "_")));
                zip.write(qrcode(id, 300));
                zip.closeEntry();
            }
            zip.finish();
            return out.toByteArray();
        } catch (Exception e) {
            throw new BizException("二维码生成失败，请稍后重试");
        }
    }

    private byte[] png(String content, int size) {
        try {
            int dim = Math.min(800, Math.max(80, size));
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 1);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, dim, dim, hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new BizException("二维码生成失败，请稍后重试");
        }
    }

    private List<String> nextCodes(String startCode, int count) {
        Pattern pattern = Pattern.compile("^([A-Za-z]*?)(\\d+)$");
        Matcher m = pattern.matcher(startCode.trim());
        if (!m.matches()) throw new BizException("起始编码需以字母或数字组成，且包含数字序号");
        String prefix = m.group(1);
        int width = m.group(2).length();
        long start = Long.parseLong(m.group(2));
        List<String> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(prefix + String.format("%0" + width + "d", start + i));
        }
        return out;
    }

    private Map<String, Object> batchResult(List<Long> success, List<Map<String, Object>> failures) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successIds", success);
        out.put("successCount", success.size());
        out.put("failCount", failures.size());
        out.put("failures", failures);
        return out;
    }

    private Map<String, Object> load(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT t.*, a.area_name, a.status AS area_status, tt.type_name, sf.surcharge_name
                FROM biz_table t
                LEFT JOIN biz_area a ON a.id = t.area_id
                LEFT JOIN biz_table_type tt ON tt.id = t.table_type_id
                LEFT JOIN biz_surcharge sf ON sf.id = t.attach_fee_id
                WHERE t.id = ? AND t.tenant_id = ? AND t.deleted_flag = 0
                """, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("桌台不存在");
        Map<String, Object> table = rows.get(0);
        if (!Ctx.hasStore(SqlUtil.longOf(table.get("store_id")))) throw new BizException(403, "无权操作该门店");
        return table;
    }

    private Map<String, Object> view(Map<String, Object> row) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(SqlUtil.longOf(row.get("id"))));
        m.put("storeId", SqlUtil.longOf(row.get("store_id")));
        m.put("areaId", String.valueOf(SqlUtil.longOf(row.get("area_id"))));
        m.put("areaName", row.get("area_name"));
        m.put("areaStatus", SqlUtil.intOf(row.get("area_status"), 1));
        m.put("tableCode", row.get("table_code"));
        m.put("tableName", row.get("table_name"));
        m.put("seatCount", SqlUtil.intOf(row.get("seat_count"), 4));
        m.put("tableTypeId", String.valueOf(SqlUtil.longOf(row.get("table_type_id"))));
        m.put("tableTypeName", row.get("type_name"));
        m.put("attachFeeId", String.valueOf(SqlUtil.longOf(row.get("attach_fee_id"))));
        m.put("attachFeeName", row.get("surcharge_name"));
        m.put("acceptReserve", SqlUtil.intOf(row.get("accept_reserve"), 1));
        m.put("scanOrderMode", row.get("scan_order_mode") == null ? "default" : row.get("scan_order_mode"));
        m.put("overtimeStartMinutes", SqlUtil.intOf(row.get("overtime_start_minutes"), 0));
        m.put("overtimeAheadMinutes", SqlUtil.intOf(row.get("overtime_ahead_minutes"), 0));
        m.put("remindTimes", SqlUtil.intOf(row.get("remind_times"), 0));
        m.put("remindIntervalMinutes", SqlUtil.intOf(row.get("remind_interval_minutes"), 5));
        m.put("sortNo", SqlUtil.intOf(row.get("sort"), 0));
        m.put("status", SqlUtil.intOf(row.get("status"), 1) == 0 ? 0 : 1);
        m.put("createdAt", SqlUtil.normalize(row.get("created_at")));
        return m;
    }

    private String checkCode(Object value, Long excludeId, long storeId) {
        String code = SqlUtil.str(value).trim();
        if (code.isEmpty()) throw new BizException("请输入桌台编码");
        if (code.length() > 20) throw new BizException("桌台编码长度不能超过 20 位");
        String sql = "SELECT COUNT(*) FROM biz_table WHERE tenant_id = ? AND store_id = ? AND table_code = ? AND deleted_flag = 0";
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId(), storeId, code));
        if (excludeId != null) {
            sql += " AND id <> ?";
            args.add(excludeId);
        }
        Long count = jdbc.queryForObject(sql, Long.class, args.toArray());
        if (count != null && count > 0) throw new BizException("桌台编码已存在");
        return code;
    }

    private String checkName(Object value) {
        String name = SqlUtil.str(value).trim();
        if (name.isEmpty()) throw new BizException("请输入桌台名称");
        if (name.length() < 2 || name.length() > 20) throw new BizException("桌台名称长度需为 2-20 个字");
        return name;
    }

    private int checkSeats(Object value) {
        int seats = SqlUtil.intOf(value, 0);
        if (seats < 1 || seats > 99) throw new BizException("请输入有效的桌台人数");
        return seats;
    }

    private long checkArea(Object value, long storeId, boolean requireEnabled) {
        long areaId = SqlUtil.longOf(value);
        if (areaId <= 0) throw new BizException("请选择区域");
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT status FROM biz_area WHERE id = ? AND tenant_id = ? AND store_id = ? AND deleted_flag = 0
                """, areaId, Ctx.tenantId(), storeId);
        if (rows.isEmpty()) throw new BizException("区域不存在");
        if (requireEnabled && SqlUtil.intOf(rows.get(0).get("status"), 1) != 1) {
            throw new BizException("所属区域已停用，请先启用区域");
        }
        return areaId;
    }

    private int areaStatus(long areaId, long storeId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT status FROM biz_area WHERE id = ? AND tenant_id = ? AND store_id = ? AND deleted_flag = 0
                """, areaId, Ctx.tenantId(), storeId);
        return rows.isEmpty() ? 0 : SqlUtil.intOf(rows.get(0).get("status"), 1);
    }

    private long checkTableType(Object value) {
        long typeId = SqlUtil.longOf(value);
        if (typeId <= 0) return 0;
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM biz_table_type WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                """, Long.class, typeId, Ctx.tenantId());
        if (count == null || count == 0) throw new BizException("餐桌类型不存在");
        return typeId;
    }

    private long checkAttachFee(Object value, long storeId) {
        long feeId = SqlUtil.longOf(value);
        if (feeId <= 0) return 0;
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM biz_surcharge
                WHERE id = ? AND tenant_id = ? AND (store_id = 0 OR store_id = ?) AND deleted_flag = 0
                """, Long.class, feeId, Ctx.tenantId(), storeId);
        if (count == null || count == 0) throw new BizException("附加费不存在");
        return feeId;
    }

    private String checkScanMode(Object value) {
        String mode = SqlUtil.str(value).trim();
        if (mode.isEmpty()) return "default";
        if (!SCAN_MODES.contains(mode)) throw new BizException("扫码下单模式不正确");
        return mode;
    }

    private int sortNo(Object value, long storeId) {
        if (value == null || String.valueOf(value).isBlank()) {
            Long count = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM biz_table WHERE tenant_id = ? AND store_id = ? AND deleted_flag = 0
                    """, Long.class, Ctx.tenantId(), storeId);
            return (int) ((count == null ? 0 : count) + 1);
        }
        return Math.max(SqlUtil.intOf(value, 0), 0);
    }

    private Overtime overtime(Map<String, Object> body) {
        int start = Math.max(SqlUtil.intOf(body.get("overtimeStartMinutes"), 0), 0);
        int ahead = Math.max(SqlUtil.intOf(body.get("overtimeAheadMinutes"), 0), 0);
        int times = Math.max(SqlUtil.intOf(body.get("remindTimes"), 0), 0);
        int interval = Math.max(SqlUtil.intOf(body.get("remindIntervalMinutes"), 0), 0);
        boolean any = start > 0 || ahead > 0 || times > 0;
        boolean full = start > 0 && ahead > 0 && times > 0 && interval > 0;
        if (!full) {
            return new Overtime(0, 0, 0, 5, any);
        }
        if (ahead >= start) throw new BizException("提前提醒分钟数需小于开始时长");
        return new Overtime(start, ahead, times, interval, false);
    }

    private boolean hasActiveBusiness(long tableId) {
        Long orders = jdbc.queryForObject("""
                SELECT COUNT(*) FROM trade_order WHERE table_id = ? AND status IN (1,2,3)
                """, Long.class, tableId);
        Long sessions = jdbc.queryForObject("""
                SELECT COUNT(*) FROM biz_table_session WHERE table_id = ? AND status IN (1,2,3)
                """, Long.class, tableId);
        return (orders != null && orders > 0) || (sessions != null && sessions > 0);
    }

    private boolean hasAnyOrder(long tableId) {
        Long orders = jdbc.queryForObject("SELECT COUNT(*) FROM trade_order WHERE table_id = ?",
                Long.class, tableId);
        Long sessions = jdbc.queryForObject("SELECT COUNT(*) FROM biz_table_session WHERE table_id = ?",
                Long.class, tableId);
        return (orders != null && orders > 0) || (sessions != null && sessions > 0);
    }

    private record Overtime(int start, int ahead, int times, int interval, boolean incomplete) {}
}
