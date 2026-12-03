#!/bin/bash
# Author: Wangqc.
#   cur_dir=$(cd "$(dirname "$0")"; pwd)

ANPM_HOME=$(dirname $(pwd))
echo $ANPM_HOME
APP_NAME='anpm-plug-server-2.0.0.jar'
if  test -z "$1" 
then
	echo "  Entry[ start|stop]"
elif [ "start" = "$1" ]
then
	cd ..
	#-Dspring.config.location=$ANPM_HOME/config/application.yml 
	nohup java -Xms256m -Xmx1024m  -jar $ANPM_HOME/$APP_NAME &
	echo 'START,OK'
	tail -f nohup.out
elif [ "stop" = "$1" ]
then
	STR_CMD=$(ps -ef |grep "anpm-plug-server")
	PID=$(echo $STR_CMD|cut -d " " -f2)
	echo  $PID
	kill -9  $PID
	echo 'STOP,OK'
else
  echo 'Entry Error[start|stop]'
  exit 1
fi
exit 0