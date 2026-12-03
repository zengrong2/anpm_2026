package com.wdkj.plugs.alarm.degradation.path.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.alarm.degradation.path.dao.click.LogDegradationEventClickMapper;
import com.wdkj.plugs.alarm.degradation.path.dao.mysql.LogDegradationEventMapper;
import com.wdkj.plugs.alarm.degradation.path.service.LogDegradationEventService;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.LogDegEventGraphQuery;
import com.wdkj.plugs.model.bo.LogDegEventQuery;
import com.wdkj.plugs.model.bo.LogDegEventInfoQuery;
import com.wdkj.plugs.model.bo.LogDegEventTrendQuery;
import com.wdkj.plugs.model.po.SnmpRepeat;
import com.wdkj.plugs.model.po.SpecialData;
import com.wdkj.plugs.model.to.TraceRouteData;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.string.StringUtils;
import com.wdkj.plugs.utils.table.DelayRecordTool;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

@Service
@Transactional(rollbackFor = Exception.class)
public class LogDegradationEventServiceImpl implements LogDegradationEventService {
	@Autowired
	private LocaleMessage localeMessage;
    @Autowired
    private LogDegradationEventMapper logDegradationEventMapper;

    @Resource
    private LogDegradationEventClickMapper logDegradationEventClickMapper;



    @Override
    public PageList<VLogDegEventLink> getDegEventList(List<Integer> clientids, LogDegEventQuery logDegEventICBCPojo, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        return logDegradationEventMapper.getDegEventList(clientids,logDegEventICBCPojo,pageBounds);
    }

    @Override
    public List<VDegEventNumber> getDegEventLinkNumber(List<Integer> clientids, LogDegEventQuery logDegEventICBCPojo) {
        List<VDegEventNumber> degEventLinkNumber_icbc = logDegradationEventMapper.getDegEventLinkNumber(clientids, logDegEventICBCPojo);
        List<VDegEventNumber> degEventLinkDegNumber_icbc = logDegradationEventMapper.getDegEventLinkDegNumber(clientids, logDegEventICBCPojo);
        VDegEventNumber degEventNumberVo = degEventLinkNumber_icbc.get(0);
        degEventNumberVo.setBrokenSeventNum(degEventLinkDegNumber_icbc.get(0).getBrokenSeventNum());
      return degEventLinkNumber_icbc;
    }

    @Override
    public PageList<VLogDegEventLinkInfo> getDegEvent(List<Integer> clientids, LogDegEventInfoQuery logDegEventInfoICBCPojo, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        return logDegradationEventMapper.getDegEvent(clientids, logDegEventInfoICBCPojo,pageBounds);
    }

    @Override
    public List<VLogDegEventLinkGraph> getDegEventLinkGraph(LogDegEventGraphQuery logDegEventGraphICBCPojo) {
        // 查出所有的专线
        List<SpecialData> specialDataList = logDegradationEventMapper.getSpecialData();
        Map<String, SpecialData> specialMap = new HashMap<>(12);
        for (SpecialData specialData: specialDataList) {
            specialMap.put(specialData.getSpecialZIp(), specialData);
        }
        //获取拓扑图
        List<VLogDegEventLinkGraph> linkGraphList = new ArrayList<>();
        Map<String,Object> logEventRoute = logDegradationEventMapper.getLogEventRoute(logDegEventGraphICBCPojo.getLogTracertId());
        JSONArray jsonArray = JSON.parseArray(String.valueOf(logEventRoute.get("trace_data")));
        //添加源ip
        linkGraphList.add(new VLogDegEventLinkGraph(logDegEventGraphICBCPojo.getSourceIp(),"0.00","0.00",0,0,0));// 添加源
        TraceRouteData traceRouteData = null;
        for (int i = 0; i < jsonArray.size(); i++) {
            //转化为封装的对象
            traceRouteData = JSONObject.toJavaObject((JSONObject)jsonArray.get(i), TraceRouteData.class);

            VLogDegEventLinkGraph linkGraph = this.getDegEventLinkGraphDelayOrLoss(logDegEventGraphICBCPojo, traceRouteData.getIp());
            if(linkGraph==null)
                linkGraph = new VLogDegEventLinkGraph(null,null,null,0,0,0);
            linkGraph.setIp(traceRouteData.getIp());
            if(logDegEventGraphICBCPojo.getTaskType()!=null&&logDegEventGraphICBCPojo.getTaskType()==2)
                linkGraph.setAvgLossValue(String.format("%.2f", traceRouteData.getLoseRate()*100));
            if (specialMap.get(traceRouteData.getIp()) != null) {// 判断是否是专线ip
                linkGraph.setIsSpecial(1);
//                linkGraphList.get(i).setIsSpecial(1);// 上一个节点也是专线
            }
            if (traceRouteData.getType() == 2) {
                linkGraph.setIsBuquan(1);
            } else if (traceRouteData.getType() == 4 || traceRouteData.getType() == 6) {
                linkGraph.setIsBroken(2);
                this.getDegEventLinkGraphLast(linkGraphList);
            } else if (traceRouteData.getType() == 3) {
                linkGraph.setIsBroken(1);
                linkGraph.setIsBuquan(1);
            } else if (traceRouteData.getType() == 5) {
                linkGraph.setIsBroken(1);
            }
            linkGraphList.add(linkGraph);
        }

        if (traceRouteData!=null&&!logDegEventGraphICBCPojo.getDestIp().equals(traceRouteData.getIp())) {// 如果最后一个点不是目的地，添加目的地节点
            VLogDegEventLinkGraph linkGraph = this.getDegEventLinkGraphDelayOrLoss(logDegEventGraphICBCPojo, logDegEventGraphICBCPojo.getDestIp());
            if(linkGraph==null)
                linkGraph = new VLogDegEventLinkGraph(null,null,null,0,0,0);
            linkGraph.setIp(logDegEventGraphICBCPojo.getDestIp());
            linkGraphList.add(linkGraph);// 添加目的节点
        }

        return linkGraphList;

    }

    private List<VLogDegEventLinkGraph> getDegEventLinkGraphLast(List<VLogDegEventLinkGraph> linkGraphList) {
        for (int j = linkGraphList.size() - 1; j >= 0; j--) {
            if("*".equals(linkGraphList.get(j).getIp())){
                linkGraphList.get(j).setIsBroken(2);
            }else{
                break;
            }
        }
        return linkGraphList;
    }


    public VLogDegEventLinkGraph getDegEventLinkGraphDelayOrLoss(LogDegEventGraphQuery logDegEventGraphICBCPojo, String curIp) {
        Map<String,Object> param = new HashMap<>(12);
        String tableName = DelayRecordTool.genLoseDataTableName(curIp);

        param.put("table_name",tableName);
        param.put("start_time",logDegEventGraphICBCPojo.getStartTime());
        param.put("end_time",logDegEventGraphICBCPojo.getEndTime());
        param.put("link_id",logDegEventGraphICBCPojo.getLinkId());
        param.put("cur_ip", IPPoolUtil.ip2int(curIp));

        return logDegradationEventClickMapper.getDegEventLinkGraphDelayOrLoss(param);

    }



    @Override
    public List<String> getCrea1teTitleList() {
        List<String> title = new ArrayList<>();
        title.add(localeMessage.getMessage("alarmDegradationPath.pathNumber"));
        title.add(localeMessage.getMessage("alarmDegradationPath.SourceIP"));
        title.add(localeMessage.getMessage("alarmDegradationPath.TargetIP"));
        title.add(localeMessage.getMessage("alarmDegradationPath.targetName"));
        title.add(localeMessage.getMessage("alarmDegradationPath.Deterioration"));

        title.add(localeMessage.getMessage("alarmDegradationPath.targetDevice"));
        title.add(localeMessage.getMessage("alarmDegradationPath.targetDevice"));
        title.add(localeMessage.getMessage("alarmDegradationPath.TDM"));
        title.add(localeMessage.getMessage("alarmDegradationPath.TargetPortNumber"));

        title.add(localeMessage.getMessage("alarmDegradationPath.mechanism"));
        title.add(localeMessage.getMessage("alarmDegradationPath.LDT"));
        title.add(localeMessage.getMessage("alarmDegradationPath.state"));
        title.add(localeMessage.getMessage("alarmDegradationPath.ATOD"));
        title.add(localeMessage.getMessage("alarmDegradationPath.CNOD"));
        title.add(localeMessage.getMessage("alarmDegradationPath.ADOD"));
        return title;
    }



    public List<VLogDegEventDelayLoss> getDegEventTraceDelayOrLossTrend(LogDegEventTrendQuery logDegEventTrendICBCPojo, String loss_type) {

        Map<String,Object> param = new HashMap<>(12);
        String tableName = DelayRecordTool.genLoseDataTableName(logDegEventTrendICBCPojo.getCur_ip());
//        String tableName = DynamicTableContext.genTraceDataTableName(logDegEventTrendICBCPojo.getCur_ip(),logDegEventTrendICBCPojo.getLink_id(),2);

        param.put("table_name",tableName);
        param.put("start_time",logDegEventTrendICBCPojo.getStart_time());
        param.put("end_time",logDegEventTrendICBCPojo.getEnd_time());
        param.put("link_id",logDegEventTrendICBCPojo.getLink_id());
        param.put("pre_ip",IPPoolUtil.ip2int(logDegEventTrendICBCPojo.getPre_ip()));
        param.put("cur_ip",IPPoolUtil.ip2int(logDegEventTrendICBCPojo.getCur_ip()));
        param.put("loss_type",loss_type);
        return logDegradationEventClickMapper.getDegEventTraceDelayOrLossTrend(param);
    }

    @Override
    public VLogDegEventLinkInfo.Loss getDegEventLossMinMax(LogDegEventInfoQuery logDegEventInfoICBCPojo, VLogDegEventLinkInfo logDegEventLinkInfoVo){
        Map<String,Object> param = new HashMap<>(12);

        String tableName = DelayRecordTool.genLoseDataTableName(logDegEventInfoICBCPojo.getDestIp());
        param.put("table_name",tableName);
        param.put("start_time",Long.valueOf(logDegEventLinkInfoVo.getLastActiveTs()) - logDegEventLinkInfoVo.getDurationOfTime());
        param.put("end_time",logDegEventLinkInfoVo.getLastActiveTs());
        param.put("cur_ip",IPPoolUtil.ip2int(logDegEventInfoICBCPojo.getDestIp()));
        param.put("link_id",logDegEventInfoICBCPojo.getLinkId());

        return logDegradationEventClickMapper.getDegEventLossMinMax(param);

    }


    @Override
    public VLogDegEventLinkInfo.Delay getDegEventDelayMinMax(LogDegEventInfoQuery logDegEventInfoICBCPojo, VLogDegEventLinkInfo logDegEventLinkInfoVo){
        Map<String,Object> param = new HashMap<>(12);
        String tableName = DelayRecordTool.genDelayDataTableName(logDegEventInfoICBCPojo.getDestIp());
        param.put("table_name",tableName);
        param.put("start_time",Long.valueOf(logDegEventLinkInfoVo.getLastActiveTs()) - logDegEventLinkInfoVo.getDurationOfTime());
        param.put("end_time",logDegEventLinkInfoVo.getLastActiveTs());
        param.put("cur_ip",IPPoolUtil.ip2int(logDegEventInfoICBCPojo.getDestIp()));
        param.put("link_id",logDegEventInfoICBCPojo.getLinkId());

        return logDegradationEventClickMapper.getDegEventDelayMinMax(param);

    }



    public List<VLogDegEventDelayLoss> getDegEventPingDelayTrend(LogDegEventTrendQuery logDegEventTrendICBCPojo) {

        Map<String,Object> param = new HashMap<>(12);
        String tableName = DelayRecordTool.genDelayDataTableName(logDegEventTrendICBCPojo.getDest_ip());

        param.put("table_name",tableName);
        param.put("start_time",logDegEventTrendICBCPojo.getStart_time());
        param.put("end_time",logDegEventTrendICBCPojo.getEnd_time());
        param.put("link_id",logDegEventTrendICBCPojo.getLink_id());
        param.put("pre_ip",IPPoolUtil.ip2int(logDegEventTrendICBCPojo.getPre_ip()));
        param.put("cur_ip",IPPoolUtil.ip2int(logDegEventTrendICBCPojo.getCur_ip()));
        return logDegradationEventClickMapper.getDegEventPingDelayTrend(param);
    }




    @Override
    public Map<String, Map<String, String>> getDevMap(User user) {
        List<SnmpRepeat> snmpRepeatList = logDegradationEventMapper.getSnmpReatInfo();
        Map<String,Map<String,String>> map = new HashMap<>(12);
        for(SnmpRepeat snmpRepeat : snmpRepeatList){
            Map<String,String> devInfo = new HashMap<>(12);
            devInfo.put("ip",snmpRepeat.getSrcIp().trim());
            devInfo.put(DEV_IP2,snmpRepeat.getDevIp());
            devInfo.put(DEV,snmpRepeat.getDevName());
            devInfo.put(NAME,snmpRepeat.getSrcName());
            devInfo.put(FACTORY,snmpRepeat.getDevFactory());
            devInfo.put(PORT1,snmpRepeat.getDevPort());
            this.setDevMap(map,devInfo);

            Map<String,String> peerInfo = new HashMap<>(12);
            peerInfo.put("ip",snmpRepeat.getDestIp().trim());
            peerInfo.put(DEV_IP2,snmpRepeat.getPeerIp());
            peerInfo.put(DEV,snmpRepeat.getPeerName());
            peerInfo.put(NAME,snmpRepeat.getDestName());
            peerInfo.put(FACTORY,snmpRepeat.getPeerFactory());
            peerInfo.put(PORT1,snmpRepeat.getPeerPort());
            this.setDevMap(map,peerInfo);
        }


//        List<SpecialData> list = logDegradationEventMapper.getSpecialData();
//        for (SpecialData specialData : list){
//            Map<String,String> devInfo = new HashMap<>(12);
//            devInfo.put("ip",specialData.getSpecialZIp().trim());
//            devInfo.put(NAME,specialData.getSpecialZIpName());
//            devInfo.put(DEV,specialData.getSpecialZEquipment());
//            devInfo.put(PORT1,specialData.getSpecialZIpPort());
//            this.setDevMap(map,devInfo);
//        }

        List<Map<String,String>> dialconfigList = logDegradationEventMapper.getDialConfig(user.getOrgId());
        for (Map<String,String> sysDialConfig : dialconfigList){
            this.setDevMap(map,sysDialConfig);
        }

        return map;
    }

    @Override
    public Map<String, Map<String, String>> getDevMap() {
        List<SnmpRepeat> snmpRepeatList = logDegradationEventMapper.getSnmpReatInfo();
        Map<String,Map<String,String>> map = new HashMap<>(12);
        for(SnmpRepeat snmpRepeat : snmpRepeatList){
            Map<String,String> devInfo = new HashMap<>(12);
            devInfo.put("ip",snmpRepeat.getSrcIp().trim());
            devInfo.put(DEV_IP2,snmpRepeat.getDevIp());
            devInfo.put(DEV,snmpRepeat.getDevName());
            devInfo.put(NAME,snmpRepeat.getSrcName());
            devInfo.put(FACTORY,snmpRepeat.getDevFactory());
            devInfo.put(PORT1,snmpRepeat.getDevPort());
            this.setDevMap(map,devInfo);

            Map<String,String> peerInfo = new HashMap<>(12);
            peerInfo.put("ip",snmpRepeat.getDestIp().trim());
            peerInfo.put(DEV_IP2,snmpRepeat.getPeerIp());
            peerInfo.put(DEV,snmpRepeat.getPeerName());
            peerInfo.put(NAME,snmpRepeat.getDestName());
            peerInfo.put(FACTORY,snmpRepeat.getPeerFactory());
            peerInfo.put(PORT1,snmpRepeat.getPeerPort());
            this.setDevMap(map,peerInfo);
        }


//        List<SpecialData> list = logDegradationEventMapper.getSpecialData();
//        for (SpecialData specialData : list){
//            Map<String,String> devInfo = new HashMap<>(12);
//            devInfo.put("ip",specialData.getSpecialZIp().trim());
//            devInfo.put(NAME,specialData.getSpecialZIpName());
//            devInfo.put(DEV,specialData.getSpecialZEquipment());
//            devInfo.put(PORT1,specialData.getSpecialZIpPort());
//            this.setDevMap(map,devInfo);
//        }

//        List<Map<String,String>> dialconfigList = logDegradationEventMapper.getDialConfig();
        List<Map<String,String>> dialconfigList = logDegradationEventMapper.getDialConfig(null);
        for (Map<String,String> sysDialConfig : dialconfigList){
            this.setDevMap(map,sysDialConfig);
        }

        return map;
    }


    private void setDevMap(Map<String,Map<String,String>> devMap, Map<String,String> devInfo){
        Map<String, String> dev = devMap.get(devInfo.get("ip"));

        if(dev==null) {dev = new HashMap<>(FIGURE_12);}

        if(StringUtils.isEmpty(dev.get(DEV_IP2))) {
            dev.put(DEV_IP2, StringUtils.isEmpty(devInfo.get(DEV_IP2)) ? "" : devInfo.get(DEV_IP2));
        }
        if(StringUtils.isEmpty(dev.get(DEV))) {
            dev.put(DEV, StringUtils.isEmpty(devInfo.get(DEV)) ? "" : devInfo.get(DEV));
        }
        if(StringUtils.isEmpty(dev.get(NAME))) {
            dev.put(NAME, StringUtils.isEmpty(devInfo.get(NAME)) ? "" : devInfo.get(NAME));
        }
        if(StringUtils.isEmpty(dev.get(FACTORY))) {
            dev.put(FACTORY, StringUtils.isEmpty(devInfo.get(FACTORY)) ? "" : devInfo.get(FACTORY));
        }
        if(StringUtils.isEmpty(dev.get(PORT1))) {
            dev.put(PORT1, StringUtils.isEmpty(devInfo.get(PORT1)) ? "" : devInfo.get(PORT1));
        }
        devMap.put(devInfo.get("ip"),dev);

    }



}
