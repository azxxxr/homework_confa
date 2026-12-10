package confa;

import java.util.List;

/** Represents a configuration value after constant substitution. */
sealed interface Value {
    record Number(String text) implements Value {}
    record Text(String text) implements Value {}
    record Array(List<Value> elements) implements Value {}
    record Dictionary(List<Entry> entries) implements Value {}
    record Entry(String name, Value value) {}
}
