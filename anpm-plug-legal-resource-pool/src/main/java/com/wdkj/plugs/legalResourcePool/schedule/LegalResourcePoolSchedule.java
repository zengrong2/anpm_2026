package com.wdkj.plugs.legalResourcePool.schedule;


import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.legalResourcePool.dao.mysql.LegalResourcePoolDao;
import com.wdkj.plugs.legalResourcePool.service.ILegalResourcePoolService;
import com.wdkj.plugs.model.po.SysDataTable;
import com.wdkj.plugs.utils.date.DateUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
public class LegalResourcePoolSchedule {
    private static final Logger logger = LoggerFactory.getLogger(LegalResourcePoolSchedule.class);
    @Autowired
    private ILegalResourcePoolService legalResourcePoolService;
    private boolean exec = false ;

    @Autowired
    private LegalResourcePoolDao legalResourcePoolDao;

    //间隔1分钟
    @Scheduled(cron = "0 0/1 * * * ? ")
    @Async("plugTaskExecutor")
    public void handleSchedule(){
        if(!exec){
            exec = true ;
            try {
                CodeTable codeTable = legalResourcePoolDao.getDefDictConfigByKey("ILLEGAL_ACCESSS_ALARM_SWITCH");
                Integer value = 0;
                if(null != codeTable){
                    value = Integer.parseInt(codeTable.getValue());
                }
                if(1 == value){
                    legalResourcePoolService.scheduleUpdateResourcePool();
                }
                //这里处理如果出现系统故障重启或者数据库连接不上超过半个小时，就把sys_data_table表合法资源池更新状态设置成待更新
                SysDataTable legalResourcePoolUpdateStatus = legalResourcePoolDao.getSysDataTableByKey("legalResourcePool");
                if(null != legalResourcePoolUpdateStatus){
                    if(StringUtils.isBlank(legalResourcePoolUpdateStatus.getLable())){
                        String nowTime = DateUtil.formatTime(new Date(), DateUtil.YYYYMMDDHHMMSS);
                        legalResourcePoolDao.updateLegalResourcePoolUpdateStatus(legalResourcePoolUpdateStatus.getId(),0,nowTime);
                    }else{
                        if("1".equals(legalResourcePoolUpdateStatus.getValue())){
                            String lastUpdateTime = legalResourcePoolUpdateStatus.getLable();
                            String nowTime = DateUtil.formatTime(new Date(), DateUtil.YYYYMMDDHHMMSS);
                            if(DateUtil.twoStringTimes(lastUpdateTime,nowTime,30)){
                                legalResourcePoolDao.updateLegalResourcePoolUpdateStatus(legalResourcePoolUpdateStatus.getId(),0,nowTime);
                            }
                        }
                    }
                }
            }catch (Exception e){
                e.printStackTrace();
                logger.error("处理生成非法介入记录失败:{}",e.getMessage(),e);
            } finally {
                exec = false ;
            }
        }
    }
}

