
# anpm-插件开发说明（2.4.1）

## 一、插件说明

   1、主要是基于2.4.0功能基础上的新增功能研发

## 二、插件项目说明
	anpm-plug-specline-healthy (专线健康档案)
	
	anpm-plug-path-quality (路径质差分析)
	
	anpm-plug-path-run (路径运行报告)
	
	anpm-plug-rp-path(中继线路监控)
	
	anpm-plug-rp-quality (中继质差分析)
	
	anpm-plug-rp-healthy (中继健康档案)
	
	anpm-plug-rp-manager (中继信息管理)
	
	anpm-plug-alarm-list (故障清单)
	
	anpm-plug-alarm-suspend-path (中断路径)
	
	anpm-plug-alarm-degradation-path (劣化路径分析)
	
	anpm-plug-alarm-node (节点对分析)
	
	anpm-plug-probe-task(探针任务)
    
    anpm-plug-probe-manager(探针管理)
	
	anpm-plug-snmp-task(SNMP任务)
    
    anpm-plug-setting（系统设置）
        
    anpm-plug-log（日志管理）

    anpm-plug-org（组织管理）

    anpm-plug-role（角色管理）

    anpm-plug-user（用户管理）
    	
	anpm-plug-email(邮件)
	
	anpm-plug-sm-path(短信)
	
	anpm-plug-sys-path(系统消息)
	
	anpm-plug-wx(微信消息)
	
	anpm-plug–dd(钉钉消息)

**
 包结构定义,详细请看工程设计章节**
 
 anpm-plug-xxxx
 
  com.wdkj.plugs.xxx
  
                 |-config
                 
                 |-dao
                 
                 |-service
                 
                 |-web
    

## 三、对应MAVEN库

a、修改maven配置 settings.xml
  <mirrors>
     <mirror>
          <id>wdkj_maven-public</id>
          <mirrorOf>*</mirrorOf>
          <name>maven-public</name>
          <url>http://10.0.0.27:8081/repository/maven-public/</url>
        </mirror>
  </mirrors>
  
b、业务插件pom.xml

    <dependency>
        <groupId>com.wdkj.plugs.common</groupId>
        <artifactId>anpm-plug-common</artifactId>
        <version>2.0.0</version>
    </dependency>


    <dependency>
        <groupId>com.wdkj.plugs.model</groupId>
        <artifactId>anpm-plug-model</artifactId>
        <version>2.0.0</version>
    </dependency>

    <dependency>
        <groupId>com.wdkj.plugs.core</groupId>
        <artifactId>anpm-plug-core</artifactId>
        <version>2.0.0</version>
    </dependency>



c、maven版本建议apache-maven-3.6.1，对应下地址：

   10.0.0.27/行业事业部/ANPM/doc/公共文档/公共工具
   
## 四、插件之间调用【RestTemplate】
 
    @Autowired
    private RestTemplate restTemplate;
      
    @Value(value = "${anpm.service.address:127.0.0.1}")
    private String serviceAddress;

    
   ** 公用接口服务**
   
     如果业务插件相互调用，可用通过这个地址进行调试研发
    
    http://10.0.0.159:2021/swagger-ui.html


## 五、GIT应用

  a、命令模拟使用
    从命令行创建一个新的仓库

    touch README.md
    git init
    git add README.md
    git commit -m "first commit"
    git remote add origin http://10.0.0.27:3000/wangqichao/anpm-plug.git
    git push -u origin master



    从命令行推送已经创建的仓库

    git remote add origin http://10.0.0.27:3000/wangqichao/anpm-plug.git
    git push -u origin master

  b、工具使用
    
     下载安装TortoiseGit（https://download.tortoisegit.org/tgit/2.11.0.0/ 
     
  c、IDE和Eclipse 可以安装git插件，一般自带Git插件   
  
##  六、数据配置(多数据源配置)
  
spring:
   application:
     name: anpm-data-proc
   datasource:
    click:
      driver-class-name: ru.yandex.clickhouse.ClickHouseDriver
      type: com.alibaba.druid.pool.DruidDataSource #ru.yandex.clickhouse.ClickHouseDriver
      jdbcUrl: jdbc:clickhouse://10.0.0.192:8123/anpm_data  #anpm_data default
      username: default
      password: 
    mysql:
      driver-class-name: com.mysql.jdbc.Driver
      type: com.alibaba.druid.pool.DruidDataSource
      jdbcUrl: jdbc:mysql://10.0.0.193:3308/anpm?useUnicode=true&characterEncoding=UTF-8&useJDBCCompliantTimezoneShift=true&useLegacyDatetimeCode=false&rewriteBatchedStatements=true&serverTimezone=Asia/Shanghai
      username: root
      password: Wdkj@2019!
    druid:
      filters: stat,wall
      initialSize: 5
      maxActive: 20
      maxPoolPreparedStatementPerConnectionSize: 20
      maxWait: 60000
      minEvictableIdleTimeMillis: 300000
      minIdle: 5
      poolPreparedStatements: true
      testOnBorrow: false
      testOnReturn: false
      testWhileIdle: true
      timeBetweenEvictionRunsMillis: 60000
      validationQuery: SELECT 1 FROM DUAL
   jpa:
      show-sql: true
      
