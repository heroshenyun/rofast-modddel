package com.rofast.boot.polish.support;

import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.node.AbsPolishNode;
import com.rofast.boot.polish.node.AndPolishNode;
import com.rofast.boot.polish.node.ExprPolishNode;
import com.rofast.boot.polish.node.NotPolishNode;
import com.rofast.boot.polish.node.OrPolishNode;
import com.rofast.boot.tools.Tools;
import lombok.extern.log4j.Log4j2;

import java.util.ArrayList;
import java.util.List;

@Log4j2
public class PolishReader {

    private final char[] cs;
    private int pos;

    private static final ThreadLocal<List<SimilarQuery>> PARSED_SIMILAR = new ThreadLocal<>();

    public static List<SimilarQuery> drainParsedSimilarQueries() {
        var list = PARSED_SIMILAR.get();
        PARSED_SIMILAR.remove();
        return list == null ? List.of() : list;
    }

    public PolishReader(String sentence) {
        this.cs = sentence.trim().toCharArray();
        this.pos = 0;
    }

    public static AbsPolishNode read(String sentence) {
        if (sentence == null || sentence.trim().isEmpty()) {
            return null;
        }
        PolishReader reader = new PolishReader(sentence);
        return reader.parse();
    }

    private AbsPolishNode parse() {
        AbsPolishNode root = null;
        while (pos < cs.length) {
            AbsPolishNode node = readNode();
            if (node == null) {
                continue;
            }
            if (root == null) {
                root = node;
            } else {
                root = new AndPolishNode(root, node);
            }
        }
        return root;
    }

    private AbsPolishNode readNode() {
        skipSpaces();
        if (pos >= cs.length) {
            return null;
        }
        char c = cs[pos];
        if (c == '(') {
            return readExpressionNode();
        }
        if (c == 'a' || c == 'o' || c == 'n') {
            return readOperatorNode();
        }
        throw new RuntimeException("无法解析的开头字符：" + c + "，位置：" + pos);
    }

    private void skipSpaces() {
        while (pos < cs.length && (cs[pos] == ' ' || cs[pos] == '\n' || cs[pos] == '\r' || cs[pos] == '\t')) {
            pos++;
        }
    }

    private AbsPolishNode readOperatorNode() {
        char[] word = readOperatorWord();
        String operator = new String(word).trim();
        return switch (operator) {
            case "and" -> buildLogicNode("and");
            case "or" -> buildLogicNode("or");
            case "not" -> buildLogicNode("not");
            default -> throw new RuntimeException("不能支持的操作符：" + operator);
        };
    }

    private char[] readOperatorWord() {
        char[] word = new char[10];
        int j = 0;
        while (pos < cs.length) {
            char c = cs[pos];
            if (c == ' ' || c == '(' || c == '\n' || c == '\r' || c == '\t') {
                break;
            }
            word[j] = c;
            j++;
            pos++;
        }
        return word;
    }

    private AbsPolishNode buildLogicNode(String logicType) {
        AbsPolishNode left = readNode();
        if (left == null) {
            throw new RuntimeException("没有读到有效字符, 请检查表达式");
        }

        if ("not".equals(logicType)) {
            return new NotPolishNode(left);
        }

        AbsPolishNode right = readRightOperand();
        if (right == null) {
            throw new RuntimeException("尝试读取" + logicType + "的右子节点的时候,没有读到有效字符, 请检查表达式");
        }

        if ("and".equals(logicType)) {
            return new AndPolishNode(left, right);
        } else {
            return new OrPolishNode(left, right);
        }
    }

    /**
     * 读取 and/or 的右操作数。
     *
     * <p>【刻意设计，非缺陷】右操作数只允许「表达式 (...)」或「and 子树」，禁止 or / not。
     * 本语法用「位置」表达优先级：or 优先级最低，只能出现在
     * (1) 某个 and/or 的最左操作数，或 (2) 顶层并列行（parse() 把连续节点隐式 AND）。
     * 如此保证语法树右倾方向永远是更紧的 and / 叶子，避免右嵌套 or 造成优先级歧义，
     * 让树形规范、可预测。</p>
     *
     * <p>语言表达力并未受损，任意 or 组合都能改写为合法形式：
     * <ul>
     *   <li>A AND (B OR C)      →  {@code and or B C A}（把 or 组放到左操作数）</li>
     *   <li>(A OR B) AND (C OR D) →  两行并列：{@code or A B} 换行 {@code or C D}（隐式 AND）</li>
     *   <li>A OR (B OR C)       →  左嵌套 {@code or or A B C}</li>
     * </ul>
     * 因此这里抛错是为了引导改用规范写法。</p>
     */
    private AbsPolishNode readRightOperand() {
        skipSpaces();
        if (pos >= cs.length) {
            return null;
        }
        char c = cs[pos];
        if (c == '(') {
            return readExpressionNode();
        }
        if (c == 'a') {
            char[] word = readOperatorWord();
            String op = new String(word).trim();
            if ("and".equals(op)) {
                return buildLogicNode("and");
            }
            throw new RuntimeException("and/or的右操作数只支持表达式或and子树，不支持：" + op);
        }
        if (c == 'o' || c == 'n') {
            char[] word = readOperatorWord();
            String op = new String(word).trim();
            // 刻意的语法约束：or/not 不能作为右操作数，记录 warn 帮助定位书写位置
            log.warn("and/or 的右操作数出现 '{}'（位置:{}）。设计上 or 优先级最低，只能置于最左操作数或另起一行靠并列形成隐式 AND。", op, pos);
            throw new RuntimeException("and/or的右操作数只支持表达式或and子树，不支持：" + op
                    + "。修正：把 or/not 子树挪到左操作数（如 and or B C A 表示 A AND (B OR C)），或将其单独成行靠顶层并列形成 AND。");
        }
        throw new RuntimeException("无法解析的右操作数，位置：" + pos);
    }

    private ExprPolishNode readExpressionNode() {
        pos++;
        char[] word = new char[cs.length];
        int j = 0;
        boolean readingStr = false;
        while (pos < cs.length) {
            char c = cs[pos];
            if (!readingStr && c == ')') {
                pos++;
                break;
            }
            if (c == '\n') {
                if (j > 0 && word[j - 1] == '\\') {
                    j--;
                } else {
                    readingStr = !readingStr;
                }
            }
            word[j] = c;
            j++;
            pos++;
        }
        return new ExprPolishNode(parseExpressionContent(word));
    }

    public static PolishExpression parseExpressionContent(char[] word) {
        char[] w1 = new char[50];
        char[] w2 = new char[10];
        char[] w3 = new char[word.length];

        int wordNo = 1;
        boolean reading = false;
        int wordIndex = 0;
        for (char c : word) {
            if (c == ' ' && wordNo != 3) {
                if (reading) {
                    reading = false;
                    wordNo++;
                }
                continue;
            }
            if (c == (char) 0) {
                break;
            }
            if (!reading) {
                reading = true;
                wordIndex = 0;
            }
            if (wordNo == 1) {
                w1[wordIndex] = c;
            } else if (wordNo == 2) {
                w2[wordIndex] = c;
            } else if (wordNo == 3) {
                w3[wordIndex] = c;
            } else {
                throw new RuntimeException("暂不支持表达式中超过三个单词");
            }
            wordIndex++;
        }

        String field = new String(w1).trim();
        String operatorStr = new String(w2).trim().toUpperCase();

        if (operatorStr.equals("SIMILAR") || operatorStr.startsWith("SIMILAR_")) {
            float weight = 1.0f;
            if (operatorStr.startsWith("SIMILAR_")) {
                try {
                    weight = Float.parseFloat(operatorStr.substring(8));
                } catch (NumberFormatException e) {
                    throw new RuntimeException("similar操作符权重解析失败，格式应为similar_0.7，当前:" + operatorStr);
                }
            }
            String rawValueStr = new String(w3).trim();
            Object rawValue;
            if (rawValueStr.startsWith("'${") && rawValueStr.endsWith("}'")) {
                rawValue = rawValueStr.substring(3, rawValueStr.length() - 2);
            } else if (rawValueStr.startsWith("${") && rawValueStr.endsWith("}")) {
                rawValue = rawValueStr.substring(2, rawValueStr.length() - 1);
            } else if (rawValueStr.startsWith("'")) {
                rawValue = rawValueStr.substring(1, rawValueStr.length() - 1);
            } else {
                rawValue = rawValueStr;
            }
            SimilarQuery sq = new SimilarQuery(field, rawValue, weight);
            List<SimilarQuery> list = PARSED_SIMILAR.get();
            if (list == null) {
                list = new ArrayList<>();
                PARSED_SIMILAR.set(list);
            }
            list.add(sq);
            return new PolishExpression("1", JudgeSymbol.EQ, 1L, ValueType.INTEGER);
        }

        if (!Tools.eq(operatorStr, (Object[]) JudgeSymbol.values())) {
            throw new RuntimeException(
                    "现在只允许(eq,not_eq,gt,gte,lt,lte,like,not_like,in,not_in,is,is_not,similar,similar_权重,has,not_has)操作符,暂不支持的操作符:" + operatorStr
            );
        }
        JudgeSymbol operator = JudgeSymbol.valueOf(operatorStr);

        if (Tools.eq(operator, JudgeSymbol.IN, JudgeSymbol.NOT_IN)) {
            String word3 = new String(w3).trim();
            if (word3.startsWith("'${") && word3.endsWith("}'")) {
                return new PolishExpression(field, operator, word3.substring(3, word3.length() - 2),
                        ValueType.LIST_PLACEHOLDER_WITH_QUOTATION);
            } else if (word3.startsWith("${") && word3.endsWith("}")) {
                return new PolishExpression(field, operator, word3.substring(2, word3.length() - 1),
                        ValueType.LIST_PLACEHOLDER);
            } else {
                return parseList(w3, field, operator);
            }
        } else if (Tools.eq(operator, JudgeSymbol.IS, JudgeSymbol.IS_NOT)) {
            String word3 = new String(w3).trim();
            if (!"NULL".equalsIgnoreCase(word3)) {
                throw new ParamDisallowedException("is 和 is_not操作符后只能接 null, 其他无效");
            }
            return new PolishExpression(field, operator, "null", ValueType.NULL);
        } else {
            String word3 = new String(w3).trim();
            if (Tools.eq(operator, JudgeSymbol.HAS, JudgeSymbol.NOT_HAS) && word3.contains(",")) {
                throw new ParamDisallowedException(
                        "has/not_has 操作符不支持多值匹配，请改用 OR/and 组合多个 has 表达式，当前值:" + word3
                );
            }
            if (word3.startsWith("'${") && word3.endsWith("}'")) {
                return new PolishExpression(field, operator, word3.substring(3, word3.length() - 2),
                        ValueType.PLACEHOLDER_WITH_QUOTATION);
            } else if (word3.startsWith("${") && word3.endsWith("}")) {
                return new PolishExpression(field, operator, word3.substring(2, word3.length() - 1),
                        ValueType.PLACEHOLDER);
            } else {
                return parseObject(w3, field, operator);
            }
        }
    }

    private static PolishExpression parseObject(char[] w3, String field, JudgeSymbol operator) {
        String str = new String(w3).trim();
        if (str.startsWith("'")) {
            return new PolishExpression(field, operator, Polish.unescape(str.substring(1, str.length() - 1)), ValueType.STRING);
        } else if ("null".equalsIgnoreCase(str)) {
            throw new ParamDisallowedException(
                    "该操作符(" + operator + ")后面接null不合适,value:" + str
            );
        } else if ("true".equalsIgnoreCase(str)) {
            return new PolishExpression(field, operator, true, ValueType.BOOL);
        } else if ("false".equalsIgnoreCase(str)) {
            return new PolishExpression(field, operator, false, ValueType.BOOL);
        } else if (str.contains(".")) {
            try {
                Object value = Tools.toDouble(str);
                return new PolishExpression(field, operator, value, ValueType.FLOAT);
            } catch (Exception e) {
                log.error("parseObject失败", e);
                throw new ParamDisallowedException("无法解析的标识符(程序认为这里应该是一个数字):" + str);
            }
        } else {
            try {
                Object value = Tools.toLong(str);
                return new PolishExpression(field, operator, value, ValueType.INTEGER);
            } catch (Exception e) {
                log.error("parseObject失败", e);
                throw new ParamDisallowedException("无法解析的标识符(程序认为这里应该是一个数字):" + str);
            }
        }
    }

    private static PolishExpression parseList(char[] w3, String field, JudgeSymbol operator) {
        List<Object> res = new ArrayList<>();
        ValueType type = ValueType.LIST;
        // 先去除操作符与值之间的多余空格,避免 w3[0] 为空格时误判为非引号列表(如 (a in      'x','y'))
        char[] cs = new String(w3).trim().toCharArray();

        if (cs.length > 0 && cs[0] == '\'') {
            type = ValueType.LIST_WITH_QUOTATION;
            StringBuilder sb = new StringBuilder();
            boolean reading = false;
            for (int i = 0; i < cs.length; i++) {
                char c = cs[i];
                if (c == '\'' && !isEscapedQuote(cs, i)) {
                    if (reading) {
                        res.add(Polish.unescape(sb.toString()));
                        sb.setLength(0);
                    }
                    reading = !reading;
                    continue;
                }
                if (reading) {
                    sb.append(c);
                }
            }
        } else {
            String str = new String(cs);
            var ss = str.split(",");
            try {
                for (String s : ss) {
                    res.add(Tools.toLong(s.trim()));
                }
            } catch (Exception e) {
                log.error("parseList失败", e);
                throw new ParamDisallowedException(
                        "无法解析的标识符(程序认为这里应该是一串用逗号分隔的数字列表):" + str
                );
            }
        }

        if (res.isEmpty()) {
            throw new ParamDisallowedException("in not_in 后面解析不到参数:" + new String(cs));
        }
        return new PolishExpression(field, operator, res, type);
    }

    /** 判断位置 i 的单引号是否被反斜杠转义：统计其前面连续反斜杠个数，奇数即被转义。 */
    private static boolean isEscapedQuote(char[] cs, int i) {
        int backslashes = 0;
        for (int k = i - 1; k >= 0 && cs[k] == '\\'; k--) {
            backslashes++;
        }
        return (backslashes & 1) == 1;
    }
}
