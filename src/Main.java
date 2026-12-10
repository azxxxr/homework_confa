package confa;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import javax.xml.stream.XMLStreamException;

/** Converts the file supplied on the command line and writes XML to standard output. */
public final class Main {
    private static final String USAGE = "Usage: confa (-i | --input) <file>";
    private static final int SUCCESS = 0;
    private static final int CONVERSION_ERROR = 1;
    private static final int USAGE_ERROR = 2;

    private Main() {}

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 1 && args[0].equals("--help")) {
            out.println(USAGE);
            return SUCCESS;
        }
        if (args.length != 2 || !(args[0].equals("-i") || args[0].equals("--input"))) {
            err.println(USAGE);
            return USAGE_ERROR;
        }

        String file = args[1];
        try {
            String source = Files.readString(Path.of(file), StandardCharsets.UTF_8);
            String xml = XmlOutput.render(Translator.translate(source));
            out.writeBytes(xml.getBytes(StandardCharsets.UTF_8));
            return SUCCESS;
        } catch (ConfigException exception) {
            err.println(file + ":" + exception.getMessage());
        } catch (IOException | InvalidPathException | XMLStreamException exception) {
            err.println(file + ": " + exception.getMessage());
        }
        return CONVERSION_ERROR;
    }
}
