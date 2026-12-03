package com.wdkj.plugs.snmptask.service.impl;

import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.wdkj.plugs.model.po.SnmpTask;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.snmptask.dao.ISnmpTaskDao;
import com.wdkj.plugs.snmptask.service.ISnmpTaskService;
import com.wdkj.plugs.utils.enu.RateTypeEnum;

import java.util.List;
import java.util.Objects;

/**
 * description:snmp任务
 * author: liupan
 * date: 2021-03-18 18:17
 **/

@Service
@Transactional(rollbackFor = Exception.class)
public class SnmpTaskServiceImpl implements ISnmpTaskService {

	@Autowired
    private ISnmpTaskDao snmpTaskMapper;

	@Override
	public void inserts(List<SnmpTask> list, Integer devId,SysGether gether,Integer factory) {
		for (SnmpTask snmpTask :list){
            SnmpTask insertTask = new SnmpTask();
            BeanUtils.copyProperties(snmpTask,insertTask);
            insertTask.setDevId(devId);
            if(gether!=null) {
                insertTask.setGetherId(gether.getId());
                insertTask.setGetherIp(gether.getIp());
            }
            String JobClass = RateTypeEnum.lable(insertTask.getRateType());
            insertTask.setJobClass(JobClass);
            //雷迅要求，以分钟为单位存入
            int rate = createExpression(insertTask.getRateUnit(), insertTask.getRate());

            insertTask.setTriggerExpression(String.valueOf(rate));
            if(insertTask.getRateType().equals(RateTypeEnum.DELAY_LOSS.code()) && factory == 2){
                insertTask.setOperationType(4);
            }else if(insertTask.getRateType().equals(RateTypeEnum.DELAY_LOSS.code()) && factory == 3){
                insertTask.setOperationType(2);
            }else if(insertTask.getRateType().equals(RateTypeEnum.DELAY_LOSS.code()) && factory == 4){
                insertTask.setOperationType(4);
            }else if(insertTask.getRateType().equals(RateTypeEnum.DELAY_LOSS.code()) && factory == 1){

                if(insertTask.getOperationType() == null || insertTask.getOperationType() != 1){
                    insertTask.setOperationType(3);
                }
            }
            snmpTaskMapper.insertSelective(insertTask);
        }
	}

//	private  Map<Integer,String> JobClassMap(){
//        Map<Integer,String> map = new HashMap<>(12);
//        map.put(1,"com.wdkj.anpm.snmpdata.gather.SnmpDelayLossGatherJob");
//        map.put(2,"com.wdkj.anpm.snmpdata.gather.SnmpFlowGatherJob");
//        map.put(3,"com.wdkj.anpm.snmpdata.gather.SnmpDeviceGatherJob");
//        return map;
//    }

	/**
    *
    * 方法摘要：构建Cron表达式
    *
    * @param rate  频率 0秒；1分；2小时；3日；4月
    * @param cycle 周期
    * @return String
    */
   public  String createLoopCronExpression(int rate, int cycle) {
       String cron = "";
       switch (rate) {
           case 1:// 每cycle秒执行一次
               cron = "0/" + cycle + " * * * * ?";
               break;
           case 2:// 每cycle分钟执行一次
               cron = "0 0/" + cycle + " * * * ?";
               break;
           case 3:// 每cycle小时执行一次
               cron = "0 0 0/" + cycle + " * * ?";
               break;
           case 4:// 每cycle天的0点执行一次
               cron = "0 0 0 1/" + cycle + " * ?";
               break;
           case 5:// 每cycle周的1号0点执行一次
               cron = "0 0 0 1/" + cycle*7 + " * ?";
               break;
           default:
               break;
       }
       return cron;
   }

    /**
     *
     * 方法摘要：构建Cron表达式,以分钟为单位
     *
     * @param rate  频率 0秒；1分；2小时；3日；4月
     * @param cycle 周期
     * @return int
     */
    public  int createExpression(int rate, int cycle) {
        int cron = 0;
        switch (rate) {
            case 1:// 每cycle秒执行一次
                cron = cycle;
                break;
            case 2:// 每cycle分钟执行一次
                cron = cycle;
                break;
            case 3:// 每cycle小时执行一次
                cron = cycle * 60;
                break;
            case 4:// 每cycle天的0点执行一次
                cron = cycle * 60 * 24;
                break;
            case 5:// 每cycle周的1号0点执行一次
                cron = cycle;
                break;
            default:
                break;
        }
        return cron;
    }

    @Transactional(rollbackFor = Exception.class)
	@Override
	public void deleteByDevId(Integer devId) {

    	snmpTaskMapper.deleteByDevId(devId);
	}

	@Override
	public List<SnmpTask> getListByDevId(Integer devId) {

		return snmpTaskMapper.getListByDevId(devId);
	}

	@Override
	public void updateStatusByDevId(Integer devId, Integer status) {
		 snmpTaskMapper.updateStatusByDevId(devId,status);
	}

}
