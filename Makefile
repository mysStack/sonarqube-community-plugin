# Build only the single-instance CE worker plugin.
SHELL := /bin/bash
.DEFAULT_GOAL := package
.DELETE_ON_ERROR:

SQ_VERSION := 26.1.0.118079
SQ_SHA256 := a35bb7a857424541cbc083374554aea76952b0fc60ba6ff36b369961e5bd1df3
APP_SHA256 := 94f620132e3362b426739b06e4b9fc6df3d2e3f7eb8f276cabe9d0159fc00245
APP_NAME := sonar-application-$(SQ_VERSION).jar
MODULE := sonarqube-community-worker-plugin
PACKAGE := io.github.mysstack.sonar.worker
override WORK := target/worker-build
override JAR := target/$(MODULE)-$(SQ_VERSION).jar
JAVAC := javac --release 21 -proc:none

# An existing installation avoids downloading the distribution.
ifeq ($(strip $(SONARQUBE_HOME)),)
APP := target/deps/$(APP_NAME)
$(APP):
	@mkdir -p target/deps
	curl --fail --silent --show-error --location --retry 3 --output "$@.zip" \
	  "https://binaries.sonarsource.com/Distribution/sonarqube/sonarqube-$(SQ_VERSION).zip"
	echo "$(SQ_SHA256)  $@.zip" | sha256sum --check -
	unzip -p "$@.zip" "sonarqube-$(SQ_VERSION)/lib/$(APP_NAME)" > "$@"
	@rm -f "$@.zip"
deps: $(APP)
else
APP := $(SONARQUBE_HOME)/lib/$(APP_NAME)
endif

.PHONY: deps validate-tag compile test package clean
deps:
	@echo "$(APP_SHA256)  $(APP)" | sha256sum --check -

# Only tagged builds set RELEASE_TAG. Never evaluate a ref name as a Make expression.
validate-tag:
	@[[ "$$RELEASE_TAG" =~ ^v[0-9]+\.[0-9]+\.[0-9]+(-rc\.[0-9]+)?$$ ]] || \
	  { echo 'Expected vX.Y.Z or vX.Y.Z-rc.N' >&2; exit 1; }

compile: deps
	@rm -rf "$(WORK)"
	@mkdir -p "$(WORK)/main" "$(WORK)/test"
	$(JAVAC) -cp "$(APP)" -d "$(WORK)/main" $(MODULE)/src/main/java/io/github/mysstack/sonar/worker/*.java
	@printf 'Premain-Class: $(PACKAGE).WorkerAgent\nImplementation-Version: %s\nSonarQube-Version: $(SQ_VERSION)\n' \
	  "$${RELEASE_TAG:-dev}" > "$(WORK)/manifest"
	jar --create --file "$(WORK)/worker.jar" --manifest "$(WORK)/manifest" --date=2026-01-01T00:00:00Z \
	  -C "$(WORK)/main" . -C "$(MODULE)/src/main/resources" .

# The agent must load without the plugin on the application classpath.
TEST_JVM = java -javaagent:"$(WORK)/worker.jar" -cp "$(APP):$(WORK)/test" $(PACKAGE).WorkerTest
test: compile
	$(JAVAC) -cp "$(APP):$(WORK)/worker.jar" -d "$(WORK)/test" $(MODULE)/src/test/java/io/github/mysstack/sonar/worker/*.java
	env -u SQ_CE_WORKERS $(TEST_JVM) 1
	SQ_CE_WORKERS=2 $(TEST_JVM) 2
	SQ_CE_WORKERS=10 $(TEST_JVM) 10

package: test
	@mv "$(WORK)/worker.jar" "$(JAR)"
	@sha256sum "$(JAR)"

clean:
	rm -rf "$(WORK)"
	rm -f "$(JAR)"
