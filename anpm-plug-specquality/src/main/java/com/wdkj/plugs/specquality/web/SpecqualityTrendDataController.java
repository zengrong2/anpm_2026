package com.wdkj.plugs.specquality.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.vo.VTrendEntity;
import com.wdkj.plugs.specquality.service.ISpecqualityTrendDataService;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.trend.TrendUtils;


import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_1;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_2;

/**
 * 专线质差分析趋势图
 *
 * @author WuJuncheng
 * @date 2021/08/05
 */
@RestController
@RequestMapping("/specqualityTrendData")

public class SpecqualityTrendDataController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static final Logger log = LoggerFactory.getLogger(SpecqualityTrendDataController.class);

    /**
     * 端口集合
     */
    private Map<String, String> portMap;
    /**
     * 设备名集合
     */
    private Map<String, String> devNameMap;

    private int queryDay;
    private DateTimeFormatter pattern = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private DateTimeFormatter dfHour = DateTimeFormatter.ofPattern("yyyy-MM-dd 00:00:00");
    @Autowired
    private ISpecqualityTrendDataService trendService;

    /*@PostMapping("/getHealthyDataTrend")
    
    public Result<?> getHealthyDataTrend(TrendRequestQuery trendRequestQuery) {
        try {
            if (StringUtils.isEmpty(trendRequestQuery.getInterfaceIp())) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.INTERFACE_IP_IS_NULL.lable());
            }
            int queryLevel = -1;
            Integer levelParam = trendRequestQuery.getLevel();
            if (levelParam == null) {
                TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(trendRequestQuery.getStartTime(), trendRequestQuery.getEndTime(), TrendUtils.DATA_TREND_TYPE, trendRequestQuery.isHigh());
                queryLevel = level.ordinal();
                trendRequestQuery.setLevel(level.ordinal());
            }
            VTrendEntity<?> trendEntity = trendService.getHealthyDataTrend(trendRequestQuery);
            trendEntity.setLevel(queryLevel == -1 ? trendRequestQuery.getLevel() : queryLevel);
            // 设置节点名称、端口
            setSnmpInfo(trendEntity, trendRequestQuery.getPreNodeIp(), trendRequestQuery.getNodeIp());

            return new Result<>(MessageEnum.SUCCESS, trendEntity);
        } catch (Exception e) {
            e.printStackTrace();
            log.error("getHealthyDataTrend is error:" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }*/

    @PostMapping("/getGoodRateTrend")
    
    public Result<?> getGoodRateTrend(HttpServletRequest request, @RequestBody SpecialIndexQuery specialIndexQuery) {
        try {
            specialIndexQuery.setOrgIds(getClientSubset(request));
            String endTime = specialIndexQuery.getEndTime();
            LocalDateTime localDateTime = LocalDateTime.parse(endTime, pattern);
            LocalDateTime ld = localDateTime.plusSeconds(1);
            specialIndexQuery.setEndTime(ld.format(pattern));
            Map<String, Object> result = trendService.getGoodRateTrend(specialIndexQuery);
            return new Result<>(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable(), result);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("specquality.DLQDAEIQTDLARAERTC"), e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR.lable());
        }
    }

    @PostMapping("/getDelayAndLostTrend")
    
    public Result<?> getDelayAndLostTrend(HttpServletRequest request, TrendRequestQuery trendRequestQuery) {
        try {
            Result<?> result = validateCommonParams(trendRequestQuery);
            if (result.getCode() == MessageEnum.FAIL.code()) {
                return result;
            }
            if (trendRequestQuery.getQueryType() != FIGURE_1 && trendRequestQuery.getQueryType() != FIGURE_2) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_CLASS_ERROR.lable());
            }
            int queryLevel = -1;
            Integer levelParam = trendRequestQuery.getLevel();
            if (levelParam == null) {
                // 4 秒，3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
                TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(trendRequestQuery.getStartTime(), trendRequestQuery.getEndTime(), TrendUtils.DELAYLOSE_TREND_TYPE, trendRequestQuery.isHigh());
                trendRequestQuery.setLevel(level.ordinal());
                queryLevel = level.ordinal();
            }
            String endTime = trendRequestQuery.getEndTime();
            LocalDateTime localDateTime = LocalDateTime.parse(endTime, pattern);
            LocalDateTime ld = localDateTime.plusSeconds(1);
            trendRequestQuery.setEndTime(ld.format(pattern));
            VTrendEntity<?> trendEntity = trendService.getDelayAndLostTrend(trendRequestQuery);
            trendEntity.setLevel(queryLevel == -1 ? trendRequestQuery.getLevel() : queryLevel);
            // 设置节点名称、端口
            setSnmpInfo(trendEntity, trendRequestQuery.getPreNodeIp(), trendRequestQuery.getNodeIp());
            return new Result<>(MessageEnum.SUCCESS, trendEntity);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("specquality.DLQDAEIODPLTC"), e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 通用参数验证
     *
     * @param trendRequestQuery 请求对象
     * @return 验证结果
     */
    private Result<?> validateCommonParams(TrendRequestQuery trendRequestQuery) {
        if (StringUtils.isEmpty(trendRequestQuery.getNodeIp())) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_NODE_IP_ERROR.lable());
        }
        if (StringUtils.isEmpty(trendRequestQuery.getPreNodeIp())) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_BF_NODE_IP_ERROR.lable());
        }
        if (StringUtils.isEmpty(trendRequestQuery.getLinkId())) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_LINK_ID_ERROR.lable());
        }
        if (StringUtils.isEmpty(trendRequestQuery.getStartTime()) || StringUtils.isEmpty(trendRequestQuery.getEndTime())) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_SEARCH_TIME_ERROR.lable());
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 设置节点名称端口信息
     *
     * @param trendEntity 趋势信息实体
     * @param srcIp       源IP
     * @param destIp      目标IP
     */
    private void setSnmpInfo(VTrendEntity<?> trendEntity, String srcIp, String destIp) {
        initDeviceInfoMap();
        Map<String, String> nodeNameMap = trendService.getNodesNameMap();
        if (devNameMap.containsKey(srcIp)) {
            trendEntity.setPreName(devNameMap.get(srcIp));
            trendEntity.setPrePort(portMap.get(srcIp));
        } else {
            if (nodeNameMap.containsKey(srcIp)) {
                trendEntity.setPreName(nodeNameMap.get(srcIp));
            }
        }
        if (devNameMap.containsKey(destIp)) {
            trendEntity.setName(devNameMap.get(destIp));
            trendEntity.setPort(portMap.get(destIp));
        } else {
            if (nodeNameMap.containsKey(destIp)) {
                trendEntity.setName(nodeNameMap.get(destIp));
            }
        }
    }

    /**
     * 初始化设备名，端口集合
     */
    private synchronized void initDeviceInfoMap() {
        //get node name
        int day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
        if (queryDay != day) {
            synchronized (this) {
                queryDay = day;
                List<Map<String, String>> snmpInfoList = trendService.getIpNamePort();
                devNameMap = new HashMap<>(12);
                portMap = new HashMap<>(12);
                snmpInfoList.forEach(info -> {
                    String ip = info.get("ip");
                    devNameMap.put(ip, info.get("devName"));
                    portMap.put(ip, info.get("devPort"));
                });
            }
        }
    }

    private String getClientSubset(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        try {
            List<Integer> orgList = user.getOrg().getChildrenIds();
            if (CollectionUtils.isEmpty(orgList)) {
                return null;
            }
            StringBuffer sb = new StringBuffer();
            for (Integer orgId : orgList) {
                sb.append(orgId).append(",");
            }
            return sb.deleteCharAt(sb.length() - 1).toString();

        } catch (Exception e) {
            log.error(localeMessage.getMessage("specquality.DLQDAFTSIOTOASAEO"), e.getMessage(), e);
        }
        return user.getOrgId().toString();
    }


}
