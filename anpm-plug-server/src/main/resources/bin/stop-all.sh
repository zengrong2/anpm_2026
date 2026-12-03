#!/bin/bash
str1=$(ps -ef |grep "anpm-plug-server")
PID=$(echo $str1|cut -d " " -f2)
echo  $PID
kill -9  $PID
echo 'STOP,OK'

#exit 0
