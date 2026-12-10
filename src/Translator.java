package confa;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;

/** Parses the input and evaluates constant declarations in source order. */
final class Translator extends ConfigBaseVisitor<Value> {
    private static final BaseErrorListener ERRORS = new BaseErrorListener() {
        @Override
        public void syntaxError(Recognizer<?, ?> recognizer, Object symbol, int line,
                                int column, String message, RecognitionException cause) {
            throw new ConfigException(line, column + 1, "syntax error: " + message);
        }
    };

    private final Map<String, Value> constants = new HashMap<>();

    static List<Value> translate(String source) {
        var lexer = new ConfigLexer(CharStreams.fromString(source));
        lexer.removeErrorListeners();
        lexer.addErrorListener(ERRORS);
        var parser = new ConfigParser(new CommonTokenStream(lexer));
        parser.removeErrorListeners();
        parser.addErrorListener(ERRORS);

        return new Translator().evaluate(parser.document());
    }

    private List<Value> evaluate(ConfigParser.DocumentContext document) {
        List<Value> values = new ArrayList<>();
        for (var statement : document.statement()) {
            if (statement.declaration() == null) {
                values.add(visit(statement.value()));
            } else {
                declare(statement.declaration());
            }
        }
        return values;
    }

    private void declare(ConfigParser.DeclarationContext declaration) {
        String name = declaration.name().getText();
        if (constants.containsKey(name)) {
            throw error(declaration.name().getStart(), "constant already declared: " + name);
        }
        constants.put(name, visit(declaration.value()));
    }

    @Override
    public Value visitIntegerValue(ConfigParser.IntegerValueContext context) {
        return new Value.Number(context.getText());
    }

    @Override
    public Value visitStringValue(ConfigParser.StringValueContext context) {
        String literal = context.getText();
        String text = literal.substring(2, literal.length() - 1);
        if (!text.codePoints().allMatch(Translator::isXmlCharacter)) {
            throw error(context.getStart(), "string contains a character forbidden in XML 1.0");
        }
        return new Value.Text(text);
    }

    @Override
    public Value visitArrayValue(ConfigParser.ArrayValueContext context) {
        return new Value.Array(context.value().stream().map(this::visit).toList());
    }

    @Override
    public Value visitDictionaryValue(ConfigParser.DictionaryValueContext context) {
        List<Value.Entry> entries = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (var entry : context.entry()) {
            String name = entry.name().getText();
            if (!names.add(name)) {
                throw error(entry.name().getStart(), "duplicate dictionary key: " + name);
            }
            entries.add(new Value.Entry(name, visit(entry.value())));
        }
        return new Value.Dictionary(entries);
    }

    @Override
    public Value visitReferenceValue(ConfigParser.ReferenceValueContext context) {
        String name = context.name().getText();
        Value value = constants.get(name);
        if (value == null) {
            throw error(context.getStart(), "unknown constant: " + name);
        }
        return value;
    }

    private static boolean isXmlCharacter(int codePoint) {
        return codePoint == '\t'
            || inRange(codePoint, 0x20, 0xD7FF)
            || inRange(codePoint, 0xE000, 0xFFFD)
            || inRange(codePoint, 0x10000, 0x10FFFF);
    }

    private static boolean inRange(int codePoint, int first, int last) {
        return codePoint >= first && codePoint <= last;
    }

    private static ConfigException error(Token token, String message) {
        return new ConfigException(token.getLine(), token.getCharPositionInLine() + 1, message);
    }
}
