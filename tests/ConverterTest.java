package confa;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import org.w3c.dom.Document;

/** End-to-end tests for the CLI, grammar, constant evaluation and XML structure. */
public final class ConverterTest {
    private static final String WEB = "examples/web.conf";
    private static final String WEATHER = "examples/weather.conf";

    private record Result(int status, String output, String error) {}

    private ConverterTest() {}

    public static void main(String[] args) throws Exception {
        testValues();
        testConstantsAndComments();
        testInvalidSyntax();
        testInvalidValues();
        testCli();
        testExamples();
        System.out.println("All six test groups passed.");
    }

    private static void testValues() throws Exception {
        Document xml = parse(convert("""
            {
                _A0 => [0 +127 -42 999999999999999999999999999999999999],
                nested => [{global => @"Привет <XML> & ]]> 😀",} {} []],
                empty => @"",
            }
            +0007
            """));
        String root = "/configuration/dictionary/entry";
        value(xml, root + "[@name='_A0']/array/number[1]", "0");
        value(xml, root + "[@name='_A0']/array/number[2]", "+127");
        value(xml, root + "[@name='_A0']/array/number[3]", "-42");
        value(xml, root + "[@name='_A0']/array/number[4]", "999999999999999999999999999999999999");
        value(xml, root + "[@name='nested']/array/dictionary[1]/entry[@name='global']/string",
            "Привет <XML> & ]]> 😀");
        value(xml, "count(" + root + "[@name='nested']/array/dictionary[2]/*)", "0");
        value(xml, "count(" + root + "[@name='nested']/array/array/*)", "0");
        value(xml, "count(" + root + "[@name='empty']/string)", "1");
        value(xml, root + "[@name='empty']/string", "");
        value(xml, "/configuration/number", "+0007");
    }

    private static void testConstantsAndComments() throws Exception {
        Document xml = parse(convert("""
            || comment with invalid input: %
            (comment
            [ discarded input || @"incomplete
            )
            global global = @"|| (comment";
            global number = -3; || trailing line comment
            global group = [$global$ {value => $number$}];
            [$group$ $number$ $global$]
            """));
        value(xml, "count(/configuration/*)", "1");
        value(xml, "/configuration/array/array/string", "|| (comment");
        value(xml, "/configuration/array/array/dictionary/entry/number", "-3");
        value(xml, "/configuration/array/number", "-3");
        value(xml, "/configuration/array/string", "|| (comment");
        value(parse(convert("global unused = [];")), "count(/configuration/*)", "0");
    }

    private static void testInvalidSyntax() throws Exception {
        failure("", ":1:1: syntax error");
        failure("1\n[2", ":2:3: syntax error");
        failure("[1, 2]", ":1:3: syntax error");
        failure("{name => 1 next => 2}", ":1:12: syntax error");
        failure("{1name => 1}", ":1:2: syntax error");
        failure("{name: 1}", ":1:6: syntax error");
        failure("global count = 2", ":1:17: syntax error");
        failure("$count", ":1:7: syntax error");
        failure("@\"unterminated", ":1:1: syntax error");
        failure("(comment\nunterminated", ":1:1: syntax error");
        failure("1\n@", ":2:1: syntax error");
    }

    private static void testInvalidValues() throws Exception {
        failure("[$missing$]", ":1:2: unknown constant: missing");
        failure("$later$ global later = 1;", ":1:1: unknown constant: later");
        failure("global a = 1;\nglobal a = 2;", ":2:8: constant already declared: a");
        failure("{name => 1, name => 2}", ":1:13: duplicate dictionary key: name");
        failure("@\"bad" + (char) 1 + "\"", ":1:1: string contains a character forbidden in XML 1.0");
    }

    private static void testCli() throws Exception {
        Result help = run("--help");
        equal(help.status(), 0, "help status");
        contains(help.output(), "--input");
        equal(help.error(), "", "help stderr");
        Result missingArgument = run("-i");
        equal(missingArgument.status(), 2, "missing argument status");
        equal(missingArgument.output(), "", "missing argument stdout");
        contains(missingArgument.error(), "Usage");
        equal(run("--config", WEB).status(), 2, "unknown flag status");
        Path missing = Files.createTempFile("confa-missing-", ".conf");
        Files.delete(missing);
        Result missingFile = run("--input", missing.toString());
        equal(missingFile.status(), 1, "missing file status");
        equal(missingFile.output(), "", "missing file stdout");
        contains(missingFile.error(), missing.toString());
    }

    private static void testExamples() throws Exception {
        Document web = parse(run("-i", WEB));
        value(web, "//entry[@name='port']/number", "+8080");
        value(web, "//entry[@name='routes']/array/string[2]", "/health");

        Document weather = parse(run("--input", WEATHER));
        value(weather, "count(//entry[@name='stations']/array/dictionary)", "2");
        value(weather, "//entry[@name='calibration']/dictionary/entry[@name='interval']/number", "60");
        value(weather, "//entry[@name='limits']/array/number[1]", "-40");
    }

    private static Result convert(String source) throws Exception {
        Path file = Files.createTempFile("confa-test-", ".conf");
        try {
            Files.writeString(file, source, StandardCharsets.UTF_8);
            return run("--input", file.toString());
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static Result run(String... args) {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        int status = Main.run(args, new PrintStream(stdout, true, StandardCharsets.UTF_8),
            new PrintStream(stderr, true, StandardCharsets.UTF_8));
        return new Result(status, stdout.toString(StandardCharsets.UTF_8), stderr.toString(StandardCharsets.UTF_8));
    }

    private static Document parse(Result result) throws Exception {
        equal(result.status(), 0, "conversion status: " + result.error());
        equal(result.error(), "", "conversion stderr");
        var factory = DocumentBuilderFactory.newInstance();
        var xml = new ByteArrayInputStream(result.output().getBytes(StandardCharsets.UTF_8));
        return factory.newDocumentBuilder().parse(xml);
    }

    private static void value(Document xml, String expression, String expected) throws Exception {
        String actual = XPathFactory.newInstance().newXPath().evaluate(expression, xml);
        equal(actual, expected, expression);
    }

    private static void failure(String source, String diagnostic) throws Exception {
        Result result = convert(source);
        equal(result.status(), 1, "invalid input status: " + source);
        equal(result.output(), "", "invalid input stdout");
        contains(result.error(), diagnostic);
    }

    private static void equal(Object actual, Object expected, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected " + expected + ", got " + actual);
        }
    }

    private static void contains(String actual, String part) {
        if (!actual.contains(part)) {
            throw new AssertionError("Expected output to contain " + part + ", got " + actual);
        }
    }
}
