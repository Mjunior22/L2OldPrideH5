@echo off
setlocal
cd /d "%~dp0"
set "DB=l2jsunrise"

if not exist "sql\login" echo ERRO: coloque este arquivo na pasta L2J_SunriseProject_Data\dist\tools & goto fim

set "MYSQL="
for /d %%d in ("%ProgramFiles%\MariaDB*") do if exist "%%d\bin\mysql.exe" set "MYSQL=%%d\bin\mysql.exe"
if not defined MYSQL for /d %%d in ("%ProgramFiles%\MySQL\MySQL Server*") do if exist "%%d\bin\mysql.exe" set "MYSQL=%%d\bin\mysql.exe"
if not defined MYSQL echo ERRO: MariaDB/MySQL nao encontrado. Instale o MariaDB primeiro. & goto fim

set /p "MYSQL_PWD=Senha do usuario root: "

"%MYSQL%" -u root -e "SELECT 1" >nul
if errorlevel 1 echo ERRO: nao conectou. Confira a senha e se o servico esta iniciado. & goto fim

"%MYSQL%" -u root -e "CREATE DATABASE %DB%"
if errorlevel 1 echo O banco %DB% ja existe. Nada foi alterado, para nao apagar contas e personagens. & goto fim

del erros_sql.log 2>nul
for %%p in (sql\login sql\game sql\game\custom sql\game\mods sql\sunrise_sql_files) do (
	echo Importando %%p ...
	for %%f in (%%p\*.sql) do "%MYSQL%" -u root --force %DB% < "%%f" 2>>erros_sql.log
)
echo.
echo Concluido. Banco: %DB%

:fim
pause
