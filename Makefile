JAVA ?= java
JAVAC ?= javac
INPUT ?= examples/web.conf

ANTLR_VERSION := 4.13.2
ANTLR_JAR ?= build/deps/antlr-$(ANTLR_VERSION)-complete.jar
ANTLR_URL := https://repo.maven.apache.org/maven2/org/antlr/antlr4/$(ANTLR_VERSION)/antlr4-$(ANTLR_VERSION)-complete.jar
GENERATED := build/generated
CLASSES := build/classes
TEST_CLASSES := build/test-classes
CLASSPATH := $(CLASSES):$(ANTLR_JAR)
SOURCES := $(wildcard src/*.java)
TEST_SOURCES := $(wildcard tests/*.java)

.PHONY: build run test clean

build: $(CLASSES)/.compiled

run: build
	@$(JAVA) -cp "$(CLASSPATH)" confa.Main --input "$(INPUT)"

test: build
	@mkdir -p "$(TEST_CLASSES)"
	@$(JAVAC) --release 17 -encoding UTF-8 -cp "$(CLASSPATH)" -d "$(TEST_CLASSES)" $(TEST_SOURCES)
	@$(JAVA) -cp "$(TEST_CLASSES):$(CLASSPATH)" confa.ConverterTest

clean:
	@rm -rf build

$(CLASSES)/.compiled: $(SOURCES) $(GENERATED)/.generated
	@mkdir -p "$(CLASSES)"
	@$(JAVAC) --release 17 -encoding UTF-8 -cp "$(ANTLR_JAR)" -d "$(CLASSES)" $(SOURCES) $(GENERATED)/*.java
	@touch "$@"

$(GENERATED)/.generated: src/Config.g4 $(ANTLR_JAR)
	@mkdir -p "$(GENERATED)"
	@cd src && $(JAVA) -jar "$(abspath $(ANTLR_JAR))" -encoding UTF-8 -package confa \
		-visitor -no-listener -o "$(abspath $(GENERATED))" Config.g4
	@touch "$@"

$(ANTLR_JAR):
	@mkdir -p "$(@D)"
	@curl -fsSL --retry 2 -o "$@.tmp" "$(ANTLR_URL)" && mv "$@.tmp" "$@"
