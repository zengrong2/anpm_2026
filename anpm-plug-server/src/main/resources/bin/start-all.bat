@echo off
rem cmd /c start dir 
echo *********************************************************************************************************************************
echo Author: Wangqc.
echo Create Date:2021 
echo *********************************************************************************************************************************
set ANPM_HOME=%cd%
echo %ANPM_HOME%
cd  %ANPM_HOME%
cd ..
c:
call  %ANPM_HOME%\stop-all.bat
java -Xms512m -Xmx1024m -jar  anpm-plug-server-2.0.0.jar
exit