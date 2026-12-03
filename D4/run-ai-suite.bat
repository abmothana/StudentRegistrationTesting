@echo off
rem Runs the AI-generated R1 suite (appendix for D7) on its own, against the same unchanged build.
setlocal
cd /d "%~dp0"
set JAR=
for %%f in (junit-platform-console-standalone*.jar) do set JAR=%%f
if exist out rmdir /s /q out
if exist out-ai rmdir /s /q out-ai
if exist results-ai rmdir /s /q results-ai
mkdir out
mkdir out-ai
mkdir results-ai
javac -d out src\registration\*.java || exit /b 1
javac -cp "out;%JAR%" -d out-ai ai-generated\*.java || exit /b 1
java -jar "%JAR%" --class-path "out;out-ai" --scan-class-path --details=tree --reports-dir=results-ai
