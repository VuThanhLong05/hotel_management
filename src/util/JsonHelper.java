package util;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tầng tiện ích (Util): Tự chuyển đổi dữ liệu Java (Map, List, Model) <-> chuỗi JSON.
 * Không cần cài thêm thư viện JSON ngoài (org.json / Gson).
 */
public class JsonHelper {

    // =========================================================================
    // PHẦN 1: CHUYỂN OBJECT JAVA SANG CHUỖI JSON (SERIALIZE)
    // =========================================================================

    /**
     * Chuyển giá trị Java bất kỳ (Map, List, String, Number, Boolean, null) thành chuỗi JSON.
     */
    public static String toJson(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof BigDecimal) {
            return ((BigDecimal) value).toPlainString();
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof Map<?, ?>) {
            StringBuilder sb = new StringBuilder();
            sb.append("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                if (!first) {
                    sb.append(",");
                }
                first = false;
                sb.append(quoteString(String.valueOf(entry.getKey())));
                sb.append(":");
                sb.append(toJson(entry.getValue()));
            }
            sb.append("}");
            return sb.toString();
        }
        if (value instanceof Collection<?>) {
            StringBuilder sb = new StringBuilder();
            sb.append("[");
            boolean first = true;
            for (Object item : (Collection<?>) value) {
                if (!first) {
                    sb.append(",");
                }
                first = false;
                sb.append(toJson(item));
            }
            sb.append("]");
            return sb.toString();
        }
        return quoteString(value.toString());
    }

    private static String quoteString(String text) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (ch < 0x20) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                }
            }
        }
        sb.append("\"");
        return sb.toString();
    }

    // =========================================================================
    // PHẦN 2: ĐỌC CHUỖI JSON TỪ CLIENT GỬI LÊN THÀNH MAP JAVA (PARSE)
    // =========================================================================

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String json) {
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        JsonParser parser = new JsonParser(json);
        Object result = parser.parseValue();
        if (!(result instanceof Map<?, ?>)) {
            throw new IllegalArgumentException("Dữ liệu JSON gửi lên phải là một Object {...}");
        }
        return (Map<String, Object>) result;
    }

    public static String getString(Map<String, Object> map, String key) {
        Object val = map.get(key);
        return val == null ? null : String.valueOf(val).trim();
    }

    public static int getInt(Map<String, Object> map, String key, int defaultValue) {
        Object val = map.get(key);
        if (val == null) {
            return defaultValue;
        }
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        String text = String.valueOf(val).trim();
        if (text.isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Giá trị '" + key + "' phải là số nguyên hợp lệ.");
        }
    }

    public static BigDecimal getBigDecimal(Map<String, Object> map, String key, BigDecimal defaultValue) {
        Object val = map.get(key);
        if (val == null) {
            return defaultValue;
        }
        String text = String.valueOf(val).trim();
        if (text.isEmpty()) {
            return defaultValue;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Giá trị '" + key + "' phải là số tiền hợp lệ.");
        }
    }

    public static boolean getBoolean(Map<String, Object> map, String key, boolean defaultValue) {
        Object val = map.get(key);
        if (val == null) {
            return defaultValue;
        }
        if (val instanceof Boolean) {
            return (Boolean) val;
        }
        return Boolean.parseBoolean(String.valueOf(val));
    }

    public static List<Integer> getIntList(Map<String, Object> map, String key) {
        List<Integer> result = new ArrayList<>();
        Object val = map.get(key);
        if (!(val instanceof Collection<?>)) {
            return result;
        }
        for (Object item : (Collection<?>) val) {
            if (item instanceof Number) {
                result.add(((Number) item).intValue());
            } else if (item != null && !String.valueOf(item).trim().isEmpty()) {
                result.add(Integer.parseInt(String.valueOf(item).trim()));
            }
        }
        return result;
    }

    private static class JsonParser {
        private final String text;
        private int pos = 0;

        JsonParser(String text) {
            this.text = text;
        }

        Object parseValue() {
            skipWhitespace();
            if (pos >= text.length()) {
                throw new IllegalArgumentException("Chuỗi JSON kết thúc đột ngột.");
            }
            char ch = text.charAt(pos);
            return switch (ch) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't' -> parseLiteral("true", Boolean.TRUE);
                case 'f' -> parseLiteral("false", Boolean.FALSE);
                case 'n' -> parseLiteral("null", null);
                default -> {
                    if (ch == '-' || (ch >= '0' && ch <= '9')) {
                        yield parseNumber();
                    }
                    throw new IllegalArgumentException("Ký tự JSON không hợp lệ tại vị trí " + pos + ": " + ch);
                }
            };
        }

        private Map<String, Object> parseObject() {
            pos++;
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            if (pos < text.length() && text.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (pos < text.length()) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expectChar(':');
                Object value = parseValue();
                map.put(key, value);
                skipWhitespace();
                if (pos < text.length() && text.charAt(pos) == ',') {
                    pos++;
                } else if (pos < text.length() && text.charAt(pos) == '}') {
                    pos++;
                    return map;
                } else {
                    throw new IllegalArgumentException("Thiếu dấu ',' hoặc '}' trong JSON Object.");
                }
            }
            throw new IllegalArgumentException("JSON Object chưa được đóng bằng '}'.");
        }

        private List<Object> parseArray() {
            pos++;
            List<Object> list = new ArrayList<>();
            skipWhitespace();
            if (pos < text.length() && text.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (pos < text.length()) {
                list.add(parseValue());
                skipWhitespace();
                if (pos < text.length() && text.charAt(pos) == ',') {
                    pos++;
                } else if (pos < text.length() && text.charAt(pos) == ']') {
                    pos++;
                    return list;
                } else {
                    throw new IllegalArgumentException("Thiếu dấu ',' hoặc ']' trong JSON Array.");
                }
            }
            throw new IllegalArgumentException("JSON Array chưa được đóng bằng ']'.");
        }

        private String parseString() {
            expectChar('"');
            StringBuilder sb = new StringBuilder();
            while (pos < text.length()) {
                char ch = text.charAt(pos++);
                if (ch == '"') {
                    return sb.toString();
                }
                if (ch == '\\') {
                    if (pos >= text.length()) {
                        throw new IllegalArgumentException("Lỗi ký tự escape trong chuỗi JSON.");
                    }
                    char esc = text.charAt(pos++);
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > text.length()) {
                                throw new IllegalArgumentException("Mã Unicode \\u không hợp lệ.");
                            }
                            String hex = text.substring(pos, pos + 4);
                            sb.append((char) Integer.parseInt(hex, 16));
                            pos += 4;
                        }
                        default -> throw new IllegalArgumentException("Ký tự escape không hỗ trợ: \\" + esc);
                    }
                } else {
                    sb.append(ch);
                }
            }
            throw new IllegalArgumentException("Chuỗi JSON chưa được đóng bằng dấu '\"'.");
        }

        private Number parseNumber() {
            int start = pos;
            if (text.charAt(pos) == '-') {
                pos++;
            }
            if (pos >= text.length() || !Character.isDigit(text.charAt(pos))) {
                throw new IllegalArgumentException("Số JSON không hợp lệ tại vị trí " + start);
            }
            while (pos < text.length() && Character.isDigit(text.charAt(pos))) {
                pos++;
            }
            boolean isDecimal = false;
            if (pos < text.length() && text.charAt(pos) == '.') {
                isDecimal = true;
                pos++;
                if (pos >= text.length() || !Character.isDigit(text.charAt(pos))) {
                    throw new IllegalArgumentException("Phần thập phân của số JSON không hợp lệ.");
                }
                while (pos < text.length() && Character.isDigit(text.charAt(pos))) {
                    pos++;
                }
            }
            if (pos < text.length() && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E')) {
                isDecimal = true;
                pos++;
                if (pos < text.length() && (text.charAt(pos) == '+' || text.charAt(pos) == '-')) {
                    pos++;
                }
                if (pos >= text.length() || !Character.isDigit(text.charAt(pos))) {
                    throw new IllegalArgumentException("Số mũ JSON không hợp lệ.");
                }
                while (pos < text.length() && Character.isDigit(text.charAt(pos))) {
                    pos++;
                }
            }
            String numStr = text.substring(start, pos);
            if (isDecimal) {
                return Double.parseDouble(numStr);
            }
            try {
                return Long.parseLong(numStr);
            } catch (NumberFormatException e) {
                return Double.parseDouble(numStr);
            }
        }

        private Object parseLiteral(String expected, Object value) {
            if (!text.startsWith(expected, pos)) {
                throw new IllegalArgumentException("Giá trị JSON không hợp lệ tại vị trí " + pos);
            }
            pos += expected.length();
            return value;
        }

        private void skipWhitespace() {
            while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
                pos++;
            }
        }

        private void expectChar(char expected) {
            if (pos >= text.length() || text.charAt(pos) != expected) {
                throw new IllegalArgumentException("Mong đợi ký tự '" + expected + "' tại vị trí " + pos);
            }
            pos++;
        }
    }
}
