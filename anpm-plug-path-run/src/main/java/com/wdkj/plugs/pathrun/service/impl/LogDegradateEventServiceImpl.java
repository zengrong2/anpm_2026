package com.wdkj.plugs.pathrun.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.LogDegEventGraphICBCQuery;
import com.wdkj.plugs.model.bo.LogDegEventICBCQuery;
import com.wdkj.plugs.model.bo.LogDegEventInfoICBCQuery;
import com.wdkj.plugs.model.po.SpecialData;
import com.wdkj.plugs.model.po.TraceRouteData;
import com.wdkj.plugs.model.vo.VDegEventNumber;
import com.wdkj.plugs.model.vo.VLogDegEventLink;
import com.wdkj.plugs.model.vo.VLogDegEventLinkGraph;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo.Delay;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo.Loss;
import com.wdkj.plugs.pathrun.dao.mysql.ILogDegradateEventDao;
import com.wdkj.plugs.pathrun.service.ILogDegradateEventService;
import com.wdkj.plugs.utils.ip.IPPoolUtil;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

@Service
@Transactional(rollbackFor = Exception.class)
public class LogDegradateEventServiceImpl implements ILogDegradateEventService {
    @Autowired
    private ILogDegradateEventDao logDegradationEventMapper;

	@Override
	public List<VDegEventNumber> getDegEventLinkICBCNumber(List<Integer> orgIds,LogDegEventICBCQuery logDegEventICBCQuery) {
		List<VDegEventNumber> degEventLinkNumberIcbc = logDegradationEventMapper.getDegEventLinkICBCNumber(orgIds, logDegEventICBCQuery);
        List<VDegEventNumber> degEventLinkDegNumberIcbc = logDegradationEventMapper.getDegEventLinkDegICBCNumber(orgIds, logDegEventICBCQuery);
        VDegEventNumber degEventNumberVo = degEventLinkNumberIcbc.get(0);
        degEventNumberVo.setBrokenSeventNum(degEventLinkDegNumberIcbc.get(0).getBrokenSeventNum());
        return degEventLinkNumberIcbc;
	}

	@Override
	public PageList<VLogDegEventLink> getDegEventICBCList(List<Integer> orgIds,
			LogDegEventICBCQuery logDegEventICBCQuery, Integer pageNo, Integer pageSize) {
		if(DEGRADATION_COUNT.equals(logDegEventICBCQuery.getFieldName())) {
			logDegEventICBCQuery.setFieldName("degradation_count");
		}else if(AVERAGE_TIME.equals(logDegEventICBCQuery.getFieldName())){
			logDegEventICBCQuery.setFieldName("average_time");
		}else if(DURATION_OF_TIME.equals(logDegEventICBCQuery.getFieldName())){
			logDegEventICBCQuery.setFieldName("duration_of_time");
		}
		PageBounds pageBounds = new PageBounds(pageNo, pageSize);
		PageList<VLogDegEventLink> pageList = (PageList<VLogDegEventLink>) logDegradationEventMapper.getBrokenEventICBCList(orgIds,logDegEventICBCQuery,pageBounds);
		return pageList;
	}

	@Override
	public PageList<VLogDegEventLinkInfo> getDegEventICBC(List<Integer> orgIds, LogDegEventInfoICBCQuery logDegEventInfoICBCQuery,
			Integer pageNo, Integer pageSize) {
		PageBounds pageBounds = new PageBounds(pageNo, pageSize);
		PageList<VLogDegEventLinkInfo> pageList=(PageList<VLogDegEventLinkInfo>)logDegradationEventMapper.getDegEventICBC(orgIds,logDegEventInfoICBCQuery,pageBounds);
		return pageList;
	}

	@Override
	public Delay getDegEventDelayMinMaxICBC(LogDegEventInfoICBCQuery logDegEventInfoICBCQuery,
			VLogDegEventLinkInfo logDegEventLinkInfoVo) {
		Map<String,Object> param = new HashMap<>(12);//DynamicTableContext
		/**
		 * 此方法已经没有使用，所以屏蔽不报错
		 */
        String tableName = "ping_table";//DelayRecordTool.getPingTableName(logDegEventInfoICBCQuery.getDestIp());
        param.put("tableName",tableName);
        param.put("startTime",Long.valueOf(logDegEventLinkInfoVo.getLastActiveTs()) - logDegEventLinkInfoVo.getDurationOfTime());
        param.put("endTime",logDegEventLinkInfoVo.getLastActiveTs());
        param.put("curIp",IPPoolUtil.ip2int(logDegEventInfoICBCQuery.getDestIp()));
        param.put("linkId",logDegEventInfoICBCQuery.getLinkId());

        return logDegradationEventMapper.getDegEventDelayMinMaxICBC(param);
	}

	@Override
	public Loss getDegEventLossMinMaxICBC(LogDegEventInfoICBCQuery logDegEventInfoICBCQuery,
			VLogDegEventLinkInfo logDegEventLinkInfoVo) {
		Map<String,Object> param = new HashMap<>(12);
        String tableName = DynamicTableContext.genTraceDataTableName(logDegEventInfoICBCQuery.getDestIp(),logDegEventInfoICBCQuery.getLinkId());
        param.put("tableName",tableName);
        param.put("startTime",Long.valueOf(logDegEventLinkInfoVo.getLastActiveTs()) - logDegEventLinkInfoVo.getDurationOfTime());
        param.put("endTime",logDegEventLinkInfoVo.getLastActiveTs());
        param.put("curIp",IPPoolUtil.ip2int(logDegEventInfoICBCQuery.getDestIp()));
        param.put("linkId",logDegEventInfoICBCQuery.getLinkId());

        return logDegradationEventMapper.getDegEventLossMinMaxICBC(param);
	}

	@Override
	public List<VLogDegEventLinkGraph> getDegEventLinkGraphICBC(LogDegEventGraphICBCQuery logDegEventGraphICBCQuery) {
		// 查出所有的专线
        List<SpecialData> specialDataList = logDegradationEventMapper.getAllSpecialList();
        Map<String, SpecialData> specialMap = new HashMap<>(12);
        for (SpecialData specialData : specialDataList) {
            specialMap.put(specialData.getSpecialZIp(), specialData);
        }
        //获取拓扑图
        List<VLogDegEventLinkGraph> linkGraphList = new ArrayList<VLogDegEventLinkGraph>();
        String traceData = logDegradationEventMapper.getTraceDataById(Long.parseLong(logDegEventGraphICBCQuery.getLogTracertId()));
        JSONArray jsonArray = JSON.parseArray(traceData);
        //添加源ip
        linkGraphList.add(new VLogDegEventLinkGraph(logDegEventGraphICBCQuery.getSourceIp(),"0.00","0.00",0,0,0));// 添加源
        TraceRouteData traceRouteData = null;
        for (int i = 0; i < jsonArray.size(); i++) {
            //转化为封装的对象
            traceRouteData = JSONObject.toJavaObject((JSONObject)jsonArray.get(i), TraceRouteData.class);

            VLogDegEventLinkGraph linkGraph = getDegEventLinkGraphDelayOrLossICBC(logDegEventGraphICBCQuery, traceRouteData.getIp());
            if(linkGraph==null)
                linkGraph = new VLogDegEventLinkGraph(null,null,null,0,0,0);
            linkGraph.setIp(traceRouteData.getIp());
            if(logDegEventGraphICBCQuery.getTaskType()!=null&&logDegEventGraphICBCQuery.getTaskType()==2)
                linkGraph.setAvgLossValue(String.format("%.2f", traceRouteData.getLose_rate()*100));
            if (specialMap.get(traceRouteData.getIp()) != null) {// 判断是否是专线ip
                linkGraph.setIsSpecial(1);
//                linkGraphList.get(i).setIsSpecial(1);// 上一个节点也是专线
            }
            if (traceRouteData.getType() == 2) {
                linkGraph.setIsBuquan(1);
            } else if (traceRouteData.getType() == 4 || traceRouteData.getType() == 6) {
                linkGraph.setIsBroken(2);
                getDegEventLinkGraphLastICBC(linkGraphList);
            } else if (traceRouteData.getType() == 3) {
                linkGraph.setIsBroken(1);
                linkGraph.setIsBuquan(1);
            } else if (traceRouteData.getType() == 5) {
                linkGraph.setIsBroken(1);
            }
            linkGraphList.add(linkGraph);
        }

        if (traceRouteData!=null&&!logDegEventGraphICBCQuery.getDestIp().equals(traceRouteData.getIp())) {// 如果最后一个点不是目的地，添加目的地节点
        	VLogDegEventLinkGraph linkGraph = getDegEventLinkGraphDelayOrLossICBC(logDegEventGraphICBCQuery, logDegEventGraphICBCQuery.getDestIp());
            if(linkGraph==null)
                linkGraph = new VLogDegEventLinkGraph(null,null,null,0,0,0);
            linkGraph.setIp(logDegEventGraphICBCQuery.getDestIp());
            linkGraphList.add(linkGraph);// 添加目的节点
        }

        return linkGraphList;
	}

	private List<VLogDegEventLinkGraph> getDegEventLinkGraphLastICBC(List<VLogDegEventLinkGraph> linkGraphList) {
		for (int j = linkGraphList.size() - 1; j >= 0; j--) {
            if("*".equals(linkGraphList.get(j).getIp())){
                linkGraphList.get(j).setIsBroken(2);
            }else{
                break;
            }
        }
        return linkGraphList;
	}

	private VLogDegEventLinkGraph getDegEventLinkGraphDelayOrLossICBC(LogDegEventGraphICBCQuery logDegEventGraphICBCQuery, String curIp) {
		Map<String,Object> param = new HashMap<>(12);
        String tableName = DynamicTableContext.genTraceDataTableName(curIp,logDegEventGraphICBCQuery.getLinkId());
        param.put("tableName",tableName);
        param.put("startTime",logDegEventGraphICBCQuery.getStartTime());
        param.put("endTime",logDegEventGraphICBCQuery.getEndTime());
        param.put("linkId",logDegEventGraphICBCQuery.getLinkId());
        param.put("curIp",IPPoolUtil.ip2int(curIp));

        return logDegradationEventMapper.getDegEventLinkGraphDelayOrLossICBC(param);
	}

    
}
