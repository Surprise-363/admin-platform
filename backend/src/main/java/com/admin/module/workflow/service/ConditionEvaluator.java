package com.admin.module.workflow.service;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 轻量条件表达式求值器：只支持字段比较与逻辑运算，不执行任意方法调用。
 * 支持：数字、字符串、true/false/null、字段名、&& || ! == != > >= < <= 及括号。
 */
public final class ConditionEvaluator {

    private ConditionEvaluator() {
    }

    public static boolean eval(String expression, Map<String, Object> vars) {
        Parser parser = new Parser(tokenize(expression), vars);
        Object value = parser.parseOr();
        parser.expectEnd();
        if (!(value instanceof Boolean b)) {
            throw new IllegalArgumentException("表达式结果不是布尔值");
        }
        return b;
    }

    public static void validate(String expression) {
        Map<String, Object> mock = new AbstractMap<>() {
            @Override
            public Object get(Object key) {
                return 0;
            }

            @Override
            public boolean containsKey(Object key) {
                return true;
            }

            @Override
            public Set<Entry<String, Object>> entrySet() {
                return Set.of();
            }
        };
        Parser parser = new Parser(tokenize(expression), mock);
        parser.parseOr();
        parser.expectEnd();
    }

    private enum Kind {NUM, STR, ID, OP, LP, RP, EOF}

    private record Token(Kind kind, String text, double num) {
    }

    private static List<Token> tokenize(String expr) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        int n = expr.length();
        while (i < n) {
            char c = expr.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == '(') {
                tokens.add(new Token(Kind.LP, "(", 0));
                i++;
                continue;
            }
            if (c == ')') {
                tokens.add(new Token(Kind.RP, ")", 0));
                i++;
                continue;
            }
            if (i + 1 < n) {
                String two = expr.substring(i, i + 2);
                if (Set.of("&&", "||", "==", "!=", ">=", "<=").contains(two)) {
                    tokens.add(new Token(Kind.OP, two, 0));
                    i += 2;
                    continue;
                }
            }
            if (c == '>' || c == '<' || c == '!') {
                tokens.add(new Token(Kind.OP, String.valueOf(c), 0));
                i++;
                continue;
            }
            if (c == '\'' || c == '"') {
                char quote = c;
                StringBuilder sb = new StringBuilder();
                i++;
                while (i < n && expr.charAt(i) != quote) {
                    if (expr.charAt(i) == '\\' && i + 1 < n) {
                        i++;
                    }
                    sb.append(expr.charAt(i));
                    i++;
                }
                if (i >= n) {
                    throw new IllegalArgumentException("字符串缺少结束引号");
                }
                i++;
                tokens.add(new Token(Kind.STR, sb.toString(), 0));
                continue;
            }
            if (Character.isDigit(c)) {
                int start = i;
                while (i < n && (Character.isDigit(expr.charAt(i)) || expr.charAt(i) == '.')) {
                    i++;
                }
                String num = expr.substring(start, i);
                tokens.add(new Token(Kind.NUM, num, Double.parseDouble(num)));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < n && (Character.isLetterOrDigit(expr.charAt(i)) || expr.charAt(i) == '_')) {
                    i++;
                }
                String word = expr.substring(start, i);
                switch (word) {
                    case "and" -> tokens.add(new Token(Kind.OP, "&&", 0));
                    case "or" -> tokens.add(new Token(Kind.OP, "||", 0));
                    case "not" -> tokens.add(new Token(Kind.OP, "!", 0));
                    default -> tokens.add(new Token(Kind.ID, word, 0));
                }
                continue;
            }
            throw new IllegalArgumentException("无法识别的字符：" + c);
        }
        tokens.add(new Token(Kind.EOF, "", 0));
        return tokens;
    }

    private static final class Parser {
        private final List<Token> tokens;
        private final Map<String, Object> vars;
        private int pos;

        private Parser(List<Token> tokens, Map<String, Object> vars) {
            this.tokens = tokens;
            this.vars = vars;
        }

        private Token peek() {
            return tokens.get(pos);
        }

        private Token next() {
            return tokens.get(pos++);
        }

        private boolean matchOp(String op) {
            Token t = peek();
            if (t.kind() == Kind.OP && t.text().equals(op)) {
                pos++;
                return true;
            }
            return false;
        }

        private void expectEnd() {
            if (peek().kind() != Kind.EOF) {
                throw new IllegalArgumentException("表达式存在多余内容");
            }
        }

        Object parseOr() {
            Object left = parseAnd();
            while (matchOp("||")) {
                Object right = parseAnd();
                left = truthy(left) || truthy(right);
            }
            return left;
        }

        Object parseAnd() {
            Object left = parseCmp();
            while (matchOp("&&")) {
                Object right = parseCmp();
                left = truthy(left) && truthy(right);
            }
            return left;
        }

        Object parseCmp() {
            Object left = parseUnary();
            for (String op : List.of("==", "!=", ">=", "<=", ">", "<")) {
                if (matchOp(op)) {
                    Object right = parseUnary();
                    return compare(op, left, right);
                }
            }
            return left;
        }

        Object parseUnary() {
            if (matchOp("!")) {
                return !truthy(parseUnary());
            }
            return parsePrimary();
        }

        Object parsePrimary() {
            Token t = next();
            switch (t.kind()) {
                case NUM:
                    return t.num();
                case STR:
                    return t.text();
                case ID:
                    if ("true".equals(t.text())) {
                        return true;
                    }
                    if ("false".equals(t.text())) {
                        return false;
                    }
                    if ("null".equals(t.text())) {
                        return null;
                    }
                    return vars.get(t.text());
                case LP:
                    Object value = parseOr();
                    Token close = next();
                    if (close.kind() != Kind.RP) {
                        throw new IllegalArgumentException("括号不匹配");
                    }
                    return value;
                default:
                    throw new IllegalArgumentException("表达式不完整");
            }
        }

        private static boolean truthy(Object value) {
            if (value instanceof Boolean b) {
                return b;
            }
            if (value instanceof Number n) {
                return n.doubleValue() != 0;
            }
            if (value == null) {
                return false;
            }
            return !"false".equalsIgnoreCase(String.valueOf(value)) && !String.valueOf(value).isBlank();
        }

        private static Object compare(String op, Object left, Object right) {
            if ("==".equals(op) || "!=".equals(op)) {
                boolean eq = equalsValue(left, right);
                return "==".equals(op) == eq;
            }
            int cmp;
            Double dl = toNumber(left);
            Double dr = toNumber(right);
            if (dl != null && dr != null) {
                cmp = Double.compare(dl, dr);
            } else if (left instanceof String ls && right instanceof String rs) {
                cmp = ls.compareTo(rs);
            } else {
                throw new IllegalArgumentException("无法比较的表达式值");
            }
            return switch (op) {
                case ">" -> cmp > 0;
                case ">=" -> cmp >= 0;
                case "<" -> cmp < 0;
                case "<=" -> cmp <= 0;
                default -> false;
            };
        }

        private static boolean equalsValue(Object left, Object right) {
            if (left == null || right == null) {
                return left == right;
            }
            Double dl = toNumber(left);
            Double dr = toNumber(right);
            if (dl != null && dr != null) {
                return Objects.equals(dl, dr);
            }
            return String.valueOf(left).equals(String.valueOf(right));
        }

        private static Double toNumber(Object value) {
            if (value instanceof Number n) {
                return n.doubleValue();
            }
            if (value instanceof String s) {
                try {
                    return Double.parseDouble(s.trim());
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            return null;
        }
    }
}