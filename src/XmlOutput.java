package confa;

import java.io.StringWriter;
import java.util.List;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

/** Serializes translated values as a single UTF-8 XML document. */
final class XmlOutput {
    private final XMLStreamWriter writer;

    private XmlOutput(XMLStreamWriter writer) {
        this.writer = writer;
    }

    static String render(List<Value> values) throws XMLStreamException {
        var output = new StringWriter();
        var writer = XMLOutputFactory.newFactory().createXMLStreamWriter(output);
        try {
            new XmlOutput(writer).writeDocument(values);
            writer.flush();
            return output.toString();
        } finally {
            writer.close();
        }
    }

    private void writeDocument(List<Value> values) throws XMLStreamException {
        writer.writeStartDocument("UTF-8", "1.0");
        open("configuration", 0);
        for (Value value : values) {
            writeValue(value, 1);
        }
        indent(0);
        writer.writeEndElement();
        writer.writeCharacters("\n");
        writer.writeEndDocument();
    }

    private void writeValue(Value value, int depth) throws XMLStreamException {
        if (value instanceof Value.Number number) {
            writeText("number", number.text(), depth);
        } else if (value instanceof Value.Text text) {
            writeText("string", text.text(), depth);
        } else if (value instanceof Value.Array array) {
            writeArray(array.elements(), depth);
        } else if (value instanceof Value.Dictionary dictionary) {
            writeDictionary(dictionary.entries(), depth);
        }
    }

    private void writeArray(List<Value> elements, int depth) throws XMLStreamException {
        open("array", depth);
        for (Value element : elements) {
            writeValue(element, depth + 1);
        }
        indent(depth);
        writer.writeEndElement();
    }

    private void writeDictionary(List<Value.Entry> entries, int depth) throws XMLStreamException {
        open("dictionary", depth);
        for (Value.Entry entry : entries) {
            open("entry", depth + 1);
            writer.writeAttribute("name", entry.name());
            writeValue(entry.value(), depth + 2);
            indent(depth + 1);
            writer.writeEndElement();
        }
        indent(depth);
        writer.writeEndElement();
    }

    private void writeText(String tag, String text, int depth) throws XMLStreamException {
        open(tag, depth);
        writer.writeCharacters(text);
        writer.writeEndElement();
    }

    private void open(String tag, int depth) throws XMLStreamException {
        indent(depth);
        writer.writeStartElement(tag);
    }

    private void indent(int depth) throws XMLStreamException {
        writer.writeCharacters("\n" + "  ".repeat(depth));
    }
}
