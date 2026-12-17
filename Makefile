# Build only the single-instance CE worker plugin.
SHELL := /bin/bash
.DEFAULT_GOAL := package
.DELETE_ON_ERROR:

SQ_VERSION := 26.1.0.118079
SQ_PARTS := $(subst ., ,$(SQ_VERSION))
SQ_LINE := $(word 1,$(SQ_PARTS)).$(word 2,$(SQ_PARTS))
SQ_SHA256 := a35bb7a857424541cbc083374554aea76952b0fc60ba6ff36b369961e5bd1df3
APP_SHA256 := 94f620132e3362b426739b06e4b9fc6df3d2e3f7eb8f276cabe9d0159fc00245
APP_NAME := sonar-application-$(SQ_VERSION).jar
MODULE := sonarqube-community-worker-plugin
PACKAGE := io.github.mysstack.sonar.worker
override WORK := target/worker-build
ifneq ($(value RELEASE_TAG),)
override PLUGIN_VERSION := $(patsubst v%,%,$(value RELEASE_TAG))
deps: validate-tag
else
override PLUGIN_VERSION := $(SQ_LINE).0-dev
endif
export PLUGIN_VERSION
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

# The first two components track SonarQube. The plugin owns the patch number.
validate-tag:
	@[[ "$$RELEASE_TAG" =~ ^v([0-9]+\.[0-9]+)\.(0|[1-9][0-9]*)(-rc\.[1-9][0-9]*)?$$ && \
	    "$${BASH_REMATCH[1]}" == "$(SQ_LINE)" ]] || \
	  { echo 'Expected v$(SQ_LINE).PATCH or v$(SQ_LINE).PATCH-rc.N (N >= 1)' >&2; exit 1; }

compile: deps
	@rm -rf "$(WORK)"
	@mkdir -p "$(WORK)/main" "$(WORK)/test"
	$(JAVAC) -cp "$(APP)" -d "$(WORK)/main" $(MODULE)/src/main/java/io/github/mysstack/sonar/worker/*.java
	@printf 'Premain-Class: $(PACKAGE).WorkerAgent\nImplementation-Version: %s\nSonarQube-Version: $(SQ_VERSION)\n' \
	  "$$PLUGIN_VERSION" > "$(WORK)/manifest"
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
	@mv "$(WORK)/worker.jar" "target/$(MODULE)-$$PLUGIN_VERSION.jar"
	@sha256sum "target/$(MODULE)-$$PLUGIN_VERSION.jar"

clean:
	rm -rf "$(WORK)"
	rm -f target/sonarqube-community-worker-plugin-*.jar

# Render both examples with the unmodified SonarSource release.
CHART_VERSION := 2026.1.2
HELM_TGZ ?= target/deps/sonarqube-$(CHART_VERSION).tgz
HELM_SHA256 := 5ea96b9ce7ea5a4bdea5c9834d55934daed674a362458c8ab34589efd7274f93

.PHONY: helm-test
helm-test:
	@if [[ ! -f "$(HELM_TGZ)" ]]; then \
	  mkdir -p "$$(dirname "$(HELM_TGZ)")" && \
	  curl -fsSL --retry 3 -o "$(HELM_TGZ).part" \
	    "https://github.com/SonarSource/helm-chart-sonarqube/releases/download/sonarqube-$(CHART_VERSION)-sonarqube-dce-$(CHART_VERSION)/sonarqube-$(CHART_VERSION).tgz" && \
	  echo "$(HELM_SHA256)  $(HELM_TGZ).part" | sha256sum -c - && \
	  mv "$(HELM_TGZ).part" "$(HELM_TGZ)"; \
	fi
	@echo "$(HELM_SHA256)  $(HELM_TGZ)" | sha256sum -c -
	python3 examples/helm/test_values.py "$(HELM_TGZ)"
