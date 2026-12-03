@echo off
rem IS 1476 Team 2 - D4. One command: compiles the unchanged application and runs the team suite.
rem Results are printed and also written to results\ (JUnit XML).
setlocal
cd /d "%~dp0"
set JAR=
for %%f in (junit-platform-console-standalone*.jar) do set JAR=%%f
if "%JAR%"=="" echo Put junit-platform-console-standalone-*.jar in this folder first. & exit /b 1
if exist out rmdir /s /q out
if exist out-tests rmdir /s /q out-tests
if exist results rmdir /s /q results
mkdir out
mkdir out-tests
mkdir results
javac -d out src\registration\*.java || exit /b 1
javac -cp "out;%JAR%" -d out-tests tests\*.java || exit /b 1
java -jar "%JAR%" --class-path "out;out-tests" --scan-class-path --details=tree --reports-dir=results
