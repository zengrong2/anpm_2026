result=`curl -s 'https://www.baidu.com/?Content=ffff&Mobile=15902829943'`
if [ $result -gt 0 ]
                      then
                          echo '1'
                      else
                          echo ${result}
                      fi"