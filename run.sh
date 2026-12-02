#!/usr/bin/env bash
# Builds Java Cert Agent and runs it on Payara Micro (the macOS / Linux twin of run.ps1).
#
#   ./run.sh                            Ollama gemma3:12b, from microprofile-config.properties
#   ./run.sh --no-build --llm claude    same WAR on Claude Opus; needs ANTHROPIC_API_KEY
#   ./run.sh --no-build --model gemma3:4b
#   ./run.sh --port 8090                if 8080 is taken
set -euo pipefail
cd "$(dirname "$0")"

PAYARA_VERSION=7.2026.11
LLM='' PROVIDER='' MODEL='' PORT=8080 BUILD=1

while [ $# -gt 0 ]; do
    case "$1" in
        --llm)      LLM=$2; shift 2 ;;
        --provider) PROVIDER=$2; shift 2 ;;
        --model)    MODEL=$2; shift 2 ;;
        --port)     PORT=$2; shift 2 ;;
        --no-build) BUILD=0; shift ;;
        -h|--help)  sed -n '2,7p' "$0"; exit 0 ;;
        *)          echo "unknown option: $1 (see --help)" >&2; exit 1 ;;
    esac
done

MICRO=${PAYARA_MICRO_JAR:-$HOME/.m2/repository/fish/payara/extras/payara-micro/$PAYARA_VERSION/payara-micro-$PAYARA_VERSION.jar}
if [ ! -f "$MICRO" ]; then
    mvn -q dependency:get "-Dartifact=fish.payara.extras:payara-micro:$PAYARA_VERSION"
fi

if [ "$BUILD" = 1 ]; then
    mvn -q clean package
fi

props=()
if [ -n "$LLM" ];      then props+=("-Dmp.config.profile=$LLM"); fi
if [ -n "$PROVIDER" ]; then props+=("-Dpayara.agentic.llm.provider=$PROVIDER"); fi
if [ -n "$MODEL" ];    then props+=("-Dpayara.agentic.llm.model=$MODEL"); fi

# ${props[@]+...} keeps an empty array safe under "set -u" in the bash 3.2 that ships with macOS.
echo "Payara Micro $PAYARA_VERSION on http://localhost:$PORT/  ${props[*]+${props[*]}}"
exec java ${props[@]+"${props[@]}"} -jar "$MICRO" \
    --deploy target/java-cert-agent.war --contextroot / --port "$PORT" --nocluster
