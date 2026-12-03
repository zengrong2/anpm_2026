package com.wdkj.plugs.specquality.handle;

import cn.hutool.core.map.MapUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.wdkj.plugs.model.bo.SpecqualityEventListQuery;
import com.wdkj.plugs.model.vo.VSpecqualityEventInfo;
import com.wdkj.plugs.specquality.dao.mysql.ISpecqualityDao;
import com.wdkj.plugs.utils.string.StringUtils;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/9/9
 * 描述：
 */
@Service
public class SpecqualityQualityServiceHandle {

    @Resource
    private ISpecqualityDao specqualityDao;

    public PageList<VSpecqualityEventInfo> getSpecialAlarmEventList(SpecqualityEventListQuery query) {
        List<VSpecqualityEventInfo> result = Lists.newLinkedList();
        List<VSpecqualityEventInfo> list = specqualityDao.getSpecialEngineAlarmList(query);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = specqualityDao.getSpecialEngineAlarmHistoryList(query);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        if (CollectionUtils.isEmpty(result)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
        specQualityInfoHandle(result);
        sort(query, result);
        int totalCount = result.size();
        List<List<VSpecqualityEventInfo>> partition = Lists.partition(result, query.getPageSize());
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        if (query.getPageNo() > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        return new PageList(partition.get(query.getPageNo() - 1), new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
    }

    private void sort(SpecqualityEventListQuery query, List<VSpecqualityEventInfo> result) {

        // 排序处理
        // 获取排序字段信息
        Comparator<VSpecqualityEventInfo> comparator = null;

        if (StringUtils.isNotBlank(query.getEventDurationOrder()) &&
                StringUtils.equalsAnyIgnoreCase(query.getEventDurationOrder(), "asc", "desc")) {

            boolean ascSort = StringUtils.equalsIgnoreCase("asc", query.getEventDurationOrder());

            comparator = (o1, o2) -> {
                Long startTs1 = Objects.isNull(o1.getDurationOfTime()) ? 0 : o1.getDurationOfTime();
                Long startTs2 = Objects.isNull(o2.getDurationOfTime()) ? 0 : o2.getDurationOfTime();
                if (ascSort) {
                    return startTs1.compareTo(startTs2);
                } else {
                    return startTs2.compareTo(startTs1);
                }
            };
        } else {

            Boolean[] descSort = new Boolean[]{true};
            if (StringUtils.isNotBlank(query.getLastEventTimeOrder())) {
                boolean b = StringUtils.equalsAnyIgnoreCase(query.getLastEventTimeOrder(), "asc", "desc");
                if (b) {
                    descSort[0] = StringUtils.equalsIgnoreCase("desc", query.getLastEventTimeOrder());
                }
            }
            // 默认按照 StartTs desc
            comparator = (o1, o2) -> {
                Long startTs1 = o1.getStartTsLong();
                Long startTs2 = o2.getStartTsLong();
                if (descSort[0]) {
                    return startTs2.compareTo(startTs1);
                } else {
                    return startTs1.compareTo(startTs2);
                }
            };
        }
        if (comparator != null) {
            Collections.sort(result, comparator);
        }

    }

    public PageList<VSpecqualityEventInfo> getSpecialEventList(SpecqualityEventListQuery query) {
        List<VSpecqualityEventInfo> result = Lists.newLinkedList();
        List<VSpecqualityEventInfo> list = specqualityDao.getSpecialEngineEventList(query);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = specqualityDao.getSpecialEngineHistoryEventList(query);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        if (CollectionUtils.isEmpty(result)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
        specQualityInfoHandle(result);
        sort(query, result);
        int totalCount = result.size();
        List<List<VSpecqualityEventInfo>> partition = Lists.partition(result, query.getPageSize());
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        if (query.getPageNo() > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        return new PageList(partition.get(query.getPageNo() - 1), new Paginator(query.getPageNo(), query.getPageSize(), totalCount));

    }


    private void specQualityInfoHandle(List<VSpecqualityEventInfo> result) {
        Set<Integer> linkIds = result.stream().map(VSpecqualityEventInfo::getLinkId).collect(Collectors.toSet());
        List<Map<String, Object>> datas = specqualityDao.getSpecialLinkData(Lists.newArrayList(linkIds));
        for (VSpecqualityEventInfo eventInfo : result) {
            Integer linkId = eventInfo.getLinkId();
            if (Objects.isNull(linkId)) {
                continue;
            }
            String errorIp = eventInfo.getErrorIp();
            Map<String, Object> dataMap = datas.stream().filter(data -> {
                return Objects.equals(linkId, MapUtil.getInt(data, "id", -1));
            }).findFirst().orElse(null);
            if (dataMap != null) {
                String destIp = MapUtil.getStr(dataMap, "destIp", "");
                String showDestIp = MapUtil.getStr(dataMap, "showDestIp", "");
                if (StringUtils.equals(destIp, errorIp)) {
                    eventInfo.setErrorIp(showDestIp);
                }
                eventInfo.setDevIp(MapUtil.getStr(dataMap, "devIp", ""));
                eventInfo.setSourceIp(MapUtil.getStr(dataMap, "sourceIp", ""));
                eventInfo.setDestIp(showDestIp);
            }
        }
    }

}
