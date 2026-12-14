SRC := $(shell find src/main/java -name '*.java')
TEST := $(shell find src/test/java -name '*.java')

.PHONY: build test jar clean

build:
	@mkdir -p out/main
	@javac -Xlint:all -d out/main $(SRC)

test: build
	@mkdir -p out/test
	@javac -cp out/main -d out/test $(TEST)
	@java -cp out/main:out/test blackjack.Tests

jar: build
	@jar --create --file blackjack.jar --main-class blackjack.Main -C out/main .
	@echo "Built blackjack.jar"

clean:
	@rm -rf out blackjack.jar
