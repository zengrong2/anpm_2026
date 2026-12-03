package com.wdkj.plugs.qualityreport.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.QualityReportQuery;
import com.wdkj.plugs.model.po.QualityReport;
import com.wdkj.plugs.model.po.QualityReportStrategy;
import com.wdkj.plugs.qualityreport.dao.mysql.QualityReportDao;
import com.wdkj.plugs.qualityreport.service.IQualityReportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@Service
public class QualityReportServiceImpl implements IQualityReportService {
    private static Logger logger = LoggerFactory.getLogger(QualityReportServiceImpl.class);

    @Autowired
    private QualityReportDao qualityReportDao;

    @Override
    public PageList<QualityReport> getPageList(User user, QualityReportQuery qualityReportQuery, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<QualityReport> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = qualityReportDao.getPageList(qualityReportQuery, pageBounds);
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                qualityReportQuery.setOrgIds(user.getOrg().getChildrenIds());
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                qualityReportQuery.setOrgIds(user.getOrg().getChildrenIds());
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                qualityReportQuery.setUserId(user.getId());
            }
        }
        pageList = qualityReportDao.getPageList(qualityReportQuery, pageBounds);

        if (!CollectionUtils.isEmpty(pageList)) {
            List<Integer> stragetyIdIds = pageList.stream().map(QualityReport::getStragetyId).distinct().collect(Collectors.toList());
            List<QualityReportStrategy> dataList = qualityReportDao.queryReportStrategy(stragetyIdIds);
            Map<Integer, QualityReportStrategy> qualityReportStrategyDataCacheMap = Maps.newHashMap();
            if (!CollectionUtils.isEmpty(dataList)) {
                qualityReportStrategyDataCacheMap.putAll(
                        dataList.stream().collect(Collectors.toMap(QualityReportStrategy::getId,t->t)));
            }

            pageList.stream().forEach(qualityReport -> {

                QualityReportStrategy qualityReportStrategy = qualityReportStrategyDataCacheMap.get(qualityReport.getStragetyId());
                if(Objects.nonNull(qualityReportStrategy)){
                    qualityReport.setStragetyName(qualityReportStrategy.getName());
                    qualityReport.setStatisticsType(qualityReportStrategy.getStatisticsType());
                }
            });
        }
        return pageList;
    }

    /*@Override
    public Map<String, Object> getEntoutReport(QualityReportQuery qualityReportQuery) {
        Map<String, Object> entoutReport = qualityReportDao.getEntoutReport(qualityReportQuery);
        if (null == entoutReport) {
            return entoutReport;
        }
        entoutReport.put("industryName", "");
        if (null != entoutReport) {
            int orgId = ObjectConvertToVarietyUtil.convertObjectToInt(entoutReport.get("orgId"));
            Industry industry = qualityReportDao.getIndustryByOrgId(orgId);
            if (null != industry) {
                entoutReport.put("industryName", industry.getName());
            }
        }
        return entoutReport;
    }

    @Override
    public Map<String, Object> getEntinReport(QualityReportQuery qualityReportQuery) {
        Map<String, Object> entinReport = qualityReportDao.getEntinReport(qualityReportQuery);
        if (null == entinReport) {
            return entinReport;
        }
        entinReport.put("industryName", "");
        if (null != entinReport) {
            int orgId = ObjectConvertToVarietyUtil.convertObjectToInt(entinReport.get("orgId"));
            Industry industry = qualityReportDao.getIndustryByOrgId(orgId);
            if (null != industry) {
                entinReport.put("industryName", industry.getName());
            }
        }
        return entinReport;
    }*/

    @Override
    public Map<String, Object> getIntranetReport(String reportCode) {
        Map<String, Object> intranetReportContent = qualityReportDao.getIntranetReportContent(reportCode);
        return intranetReportContent;
    }

    @Override
    public Map<String, Object> getSpecialReport(String reportCode) {
        Map<String, Object> specialReportContent = qualityReportDao.getSpecialReportContent(reportCode);
        return specialReportContent;
    }

    @Override
    public Map<String, Object> getRepeatReport(String reportCode) {
        Map<String, Object> repeatReportContent = qualityReportDao.getRepeatReportContent(reportCode);
        return repeatReportContent;
    }

    @Override
    public Map<String, Object> getWiFiReport(String reportCode) {
        Map<String, Object> wiFiReportContent = qualityReportDao.getWiFiReportContent(reportCode);
        if (null != wiFiReportContent) {
            wiFiReportContent.put("industryName", "");
//            int orgId = ObjectConvertToVarietyUtil.convertObjectToInt(wiFiReportContent.get("orgId"));
//            Industry industry = qualityReportDao.getIndustryByOrgId(orgId);
//            if (null != industry) {
//                wiFiReportContent.put("industryName", industry.getName());
//            }
        }
        return wiFiReportContent;
    }

    @Override
    public Map<String, Object> getMainReport(String reportCode) {
        Map<String, Object> mainReportContent = qualityReportDao.getMainReportContent(reportCode);
        return mainReportContent;
    }

    @Override
    public Map<String, Object> getFirstReport(String reportCode) {
        Map<String, Object> firstReportContent = qualityReportDao.getFirstReportContent(reportCode);
        return firstReportContent;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Integer> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        // 修改自定义报表策略状态
//        List<Integer> reportStrategyIds = qualityReportDao.selectReportStrategyByCustomReport(ids);
//        if(!CollectionUtils.isEmpty(reportStrategyIds)){
//            qualityReportDao.updateReportStrategyByReportStatus(reportStrategyIds);
//        }
        qualityReportDao.deleteByIds(ids);
    }
}
