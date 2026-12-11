package com.example.btlandroi.util;

import com.example.btlandroi.data.model.TransactionDetail;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.TimeZone;

/**
 * Xuất danh sách giao dịch ra CSV. Chủ sở hữu: TV3.
 *
 * Các điểm kỹ thuật:
 *  1. UTF-8 CÓ BOM (EF BB BF): thiếu BOM thì Excel trên Windows đọc theo bảng mã ANSI
 *     và tiếng Việt bị lỗi font ("Ä‚n uá»‘ng").
 *  2. Escape theo RFC 4180: ô chứa dấu phẩy, nháy kép hoặc xuống dòng được bọc trong "...",
 *     nháy kép bên trong được nhân đôi.
 *  3. Chống "CSV injection": ô văn bản bắt đầu bằng = + - @ bị Excel hiểu là công thức,
 *     nên thêm dấu ' phía trước. Cột số tiền là số thuần nên không bị ảnh hưởng.
 *  4. Số tiền ghi dạng số nguyên không dấu phân cách (1250000) để Excel cộng được.
 *  5. Dòng kết thúc bằng CRLF theo RFC 4180.
 *
 * Lưu ý cho báo cáo: Excel cài đặt vùng Việt Nam dùng dấu ';' làm phân cách danh sách,
 * nên có thể dồn mọi thứ vào một cột khi mở trực tiếp. Khi đó dùng Data → From Text/CSV
 * và chọn Delimiter = Comma. Không thêm dòng "sep=," vì nó làm Excel bỏ qua BOM.
 */
public final class CsvExporter {

    public static final String MIME_TYPE = "text/csv";
    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final String[] HEADER = {"Ngày", "Loại", "Danh mục", "Ví", "Số tiền (đồng)", "Ghi chú", "Thẻ"};

    private CsvExporter() { }

    /** Ghi BOM + tiêu đề + dữ liệu vào luồng ra. Không đóng {@code os} (để bên gọi tự đóng). */
    public static void write(OutputStream os, List<TransactionDetail> rows, TimeZone tz) throws IOException {
        os.write(UTF8_BOM);
        Writer w = new OutputStreamWriter(os, StandardCharsets.UTF_8);
        writeLine(w, HEADER);
        for (TransactionDetail d : rows) {
            writeLine(w, toCells(d, tz));
        }
        w.flush();
    }

    static String[] toCells(TransactionDetail d, TimeZone tz) {
        return new String[]{
                PeriodUtils.formatDateTime(d.transaction.date, tz),
                d.transaction.type == Constants.TYPE_INCOME ? "Thu" : "Chi",
                text(d.categoryName),
                text(d.walletName),
                // Cột "Số tiền (đồng)": luôn là VND (ví ngoại tệ đã quy đổi theo tỷ giá lúc giao dịch).
                Long.toString(d.transaction.amountVnd > 0 ? d.transaction.amountVnd : d.transaction.amount),
                text(d.transaction.note),
                text(d.transaction.tags)
        };
    }

    /** Ghi một dòng CSV (đã escape) kết thúc bằng CRLF. */
    public static void writeLine(Writer w, String[] cells) throws IOException {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) w.write(',');
            w.write(escape(cells[i]));
        }
        w.write("\r\n");
    }

    /** Escape một ô theo RFC 4180. */
    public static String escape(String s) {
        if (s == null) return "";
        boolean needQuote = s.indexOf(',') >= 0 || s.indexOf('"') >= 0
                || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0;
        if (!needQuote) return s;
        return '"' + s.replace("\"", "\"\"") + '"';
    }

    /** Vô hiệu hóa công thức ở ô văn bản do người dùng nhập. */
    public static String text(String s) {
        if (s == null || s.isEmpty()) return "";
        char c = s.charAt(0);
        if (c == '=' || c == '+' || c == '-' || c == '@' || c == '\t' || c == '\r') return "'" + s;
        return s;
    }

    /** Tên file gợi ý, ví dụ "chi-tieu_2026-11-30.csv". */
    public static String suggestedFileName(long now, TimeZone tz) {
        java.util.Calendar c = java.util.Calendar.getInstance(tz);
        c.setTimeInMillis(now);
        return String.format(java.util.Locale.ROOT, "chi-tieu_%04d-%02d-%02d.csv",
                c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1,
                c.get(java.util.Calendar.DAY_OF_MONTH));
    }
}
