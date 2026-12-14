#!/bin/sh
set -eu
cd "$(dirname "$0")"
TASK_CLASSES=$(mktemp -d)
trap 'rm -rf "$TASK_CLASSES"' EXIT
javac -d "$TASK_CLASSES" app/src/main/java/kr/showerhelper/app/ArrivalPolicy.java app/src/main/java/kr/showerhelper/app/TimerPolicy.java app/src/main/java/kr/showerhelper/app/LockPolicy.java app/src/main/java/kr/showerhelper/app/GuardPolicy.java app/src/main/java/kr/showerhelper/app/DeparturePolicy.java tests/DeparturePolicyTest.java tests/PolicyTest.java tests/GuardPolicyTest.java
java -cp "$TASK_CLASSES" kr.showerhelper.app.PolicyTest

java -cp "$TASK_CLASSES" kr.showerhelper.app.GuardPolicyTest

java -cp "$TASK_CLASSES" kr.showerhelper.app.DeparturePolicyTest
