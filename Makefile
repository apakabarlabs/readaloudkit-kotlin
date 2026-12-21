.DEFAULT_GOAL := build
SHELL := /bin/bash

.PHONY: build test test-build docs comments lint lint-fix format install install-tools publish publish-central publish-local publish-check

install-tools:
	python3 -m pip install --quiet --upgrade git+https://github.com/botforge-pro/commentcensor.git

comments:
	commentcensor .

TEST_TOOLS_VERSION = v0.1.0
TEST_LIMITER = build/$(TEST_TOOLS_VERSION)/time-limit

$(TEST_LIMITER):
	GOBIN="$(CURDIR)/$(@D)" go install github.com/botforge-pro/time-limit@$(TEST_TOOLS_VERSION)

test: $(TEST_LIMITER)
	'$(TEST_LIMITER)' 560 $(MAKE) test-run

.PHONY: test-run benchmark benchmark-run
test-run:
	./gradlew --no-daemon test $(if $(TEST),--tests '$(TEST)' --rerun)

benchmark: $(TEST_LIMITER)
	'$(TEST_LIMITER)' 560 $(MAKE) benchmark-run

benchmark-run:
	./gradlew --no-daemon test -PalignmentBenchmark --tests AlignmentTimingTest --rerun
	grep 'Median alignment time' build/test-results/test/*AlignmentTimingTest.xml

test-build:
	./gradlew compileTestKotlin

docs:
	./gradlew dokkaGeneratePublicationHtml

lint: comments
	./gradlew ktlintCheck
	mkdir -p build
	set -o pipefail; ./gradlew detektMain --rerun detektTest --rerun 2>&1 | tee build/detekt.log
	! grep "compiler errors found during analysis" build/detekt.log

lint-fix:
	./gradlew ktlintFormat

format: lint-fix

install:
	$(MAKE) install-tools
	./gradlew --version

build: lint test-build test docs
	./gradlew assemble

publish:
	@test -n "$(CI)" || { echo "publish runs in the release workflow, not locally" >&2; exit 1; }
	./gradlew publishAllPublicationsToGitHubPackagesRepository

publish-central:
	@test -n "$(CI)" || { echo "publish-central runs in the Maven Central workflow, not locally" >&2; exit 1; }
	./gradlew publishAndReleaseToMavenCentral

publish-local:
	./gradlew publishToMavenLocal

publish-check:
	./gradlew publishAllPublicationsToBuildRepository
