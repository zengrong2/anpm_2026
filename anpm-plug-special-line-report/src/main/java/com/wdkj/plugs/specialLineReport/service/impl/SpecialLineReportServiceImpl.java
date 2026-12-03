package com.wdkj.plugs.specialLineReport.service.impl;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.*;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;

import com.wdkj.plugs.model.bo.SpecialLineReportQuery;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.SpecialLineReport;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.specialLineReport.dao.mysql.SpecialLineReportDao;
import com.wdkj.plugs.specialLineReport.service.*;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.io.File;
import java.util.*;
import java.util.stream.Collectors;
import com.wdkj.plugs.specialLineReport.utils.*;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_90;


/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@Service
public class SpecialLineReportServiceImpl implements ISpecialLineReportService {

	@Autowired
	private LocaleMessage localeMessage;

	private static Logger logger = LoggerFactory.getLogger(SpecialLineReportServiceImpl.class);

	@Autowired
	private SpecialLineReportDao specialLineReportDao;

	@Autowired
	private ILineMonitoringReportService lineMonitoringReportService;

	@Autowired
	private ILineAssessmentChecklistService lineAssessmentChecklistService;

	@Autowired
	private ILineAlarmListService lineAlarmListService;

	@Autowired
	private IAddSnmpAlarmService addSnmpAlarmService;

	@Resource
	private ILanguageConfigService languageConfigService;

	@Value("${anpm.specialLineReport-path:/web/specialLineReport/}")
	private String specialLineReportPath = "";

	private String[] categorizePaths = {"lineMonitoringReport","lineAlarmList","lineAssessmentChecklist","addSnmpAlarm","flowOverLimitList","openDeliveryReport","serviceReportAttachment","quarterlyInspectionStatistics"};

	@Override
	public PageList<SpecialLineReportVo> getPageList(SpecialLineReportQuery specialLineReportQuery) {
		if (StringUtils.isNotBlank(specialLineReportQuery.getFieldName())) {
			if(StringUtils.isNotBlank(specialLineReportQuery.getOrderBy()) && ("normal").equals(specialLineReportQuery.getOrderBy())){
				specialLineReportQuery.setFieldName("");
				specialLineReportQuery.setOrderBy("");
			}else{
				if ("generateTime".equalsIgnoreCase(specialLineReportQuery.getFieldName())) {
					specialLineReportQuery.setFieldName("slr.generate_time");
				}else if ("fileSize".equalsIgnoreCase(specialLineReportQuery.getFieldName())) {
					/*specialLineReportQuery.setFieldName("CAST(REPLACE(slr.file_size, ' KB', '') AS DECIMAL)");*/
					specialLineReportQuery.setFieldName("CAST(REGEXP_REPLACE(slr.file_size, '[^0-9.]', '', 'g') AS DECIMAL)");
				}
			}
		}
		PageBounds pageBounds = new PageBounds(specialLineReportQuery.getPageNo(), specialLineReportQuery.getPageSize());
		List<Group> groups = specialLineReportDao.findGroupInfo(specialLineReportQuery.getOrgIds());
		Map<Integer,String> groupMap = new HashMap<>();
		if(!CollectionUtils.isEmpty(groups)){
			groupMap = groups.stream().collect(Collectors.toMap(Group::getId,Group::getName));
		}
		if(StringUtils.isNotBlank(specialLineReportQuery.getStatisticalDimension())){
			List<Integer> statisticalDimensions = Arrays.asList(specialLineReportQuery.getStatisticalDimension().split(",")).stream().map(statisticalDimension->Integer.parseInt(statisticalDimension)).collect(Collectors.toList());
			specialLineReportQuery.setStatisticalDimensions(statisticalDimensions);
		}
		PageList<SpecialLineReportVo> pageList = specialLineReportDao.getPageList(specialLineReportQuery, pageBounds);
		if(!CollectionUtils.isEmpty(pageList)){
			Map<Integer, String> finalGroupMap = groupMap;
			pageList.forEach(item->{
				item.setGenerateTime(DateUtil.date2Str(item.getGenerateTimeDate(), DateUtil.YYYYMMDDHHMMSS));
				item.setStartTime(DateUtil.date2Str(item.getStartTimeDate(), DateUtil.DAY_FORMAT_STR));
				item.setEndTime(DateUtil.date2Str(item.getEndTimeDate(), DateUtil.DAY_FORMAT_STR));
				if(StringUtils.isNotBlank(item.getGroupIds())){
					List<String> groupIds = Arrays.asList(item.getGroupIds().split(","));
					List<String> groupNames = groupIds.stream().distinct().filter(StringUtils::isNotBlank).map(groupId -> finalGroupMap.getOrDefault(Integer.parseInt(groupId), "")).collect(Collectors.toList());
					item.setGroupNames(groupNames.stream().collect(Collectors.joining(",")));
				}
			});
		}
		return pageList;
	}


	@Override
	public List<SpecialLineReportVo> findProgressBarlist(SpecialLineReportQuery specialLineReportQuery) {
		List<SpecialLineReportVo> pageList = specialLineReportDao.findProgressBarlist(specialLineReportQuery);
		if(!CollectionUtils.isEmpty(pageList)){
			pageList.forEach(item->{
				item.setGenerateTime(DateUtil.date2Str(item.getGenerateTimeDate(), DateUtil.YYYYMMDDHHMMSS));
			});
		}
		return pageList;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Result<?> insert(SpecialLineReport specialLineReport,List<Integer> orgIds,HttpServletRequest request) {
		specialLineReport.setStatus(0);
		specialLineReport.setCreateTime(new Date());
		specialLineReportDao.insert(specialLineReport);
//		if(BaseConstant.FIGURE_0 == specialLineReport.getType()){
//			lineMonitoringReportService.generateReport(specialLineReport,orgIds,request);
//		}else if(BaseConstant.FIGURE_1 == specialLineReport.getType()){
//			lineAlarmListService.generateReport(specialLineReport,orgIds,request);
//		}else if(BaseConstant.FIGURE_2 == specialLineReport.getType()){
//			lineAssessmentChecklistService.generateReport(specialLineReport,orgIds,request);
//		}else if(BaseConstant.FIGURE_3 == specialLineReport.getType()){
//			addSnmpAlarmService.generateReport(specialLineReport,orgIds,request);
//		}
		LogContent data = new LogContent();
		data.setId(specialLineReport.getId() != null ? String.valueOf(specialLineReport.getId()) : "");
		return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
	}



	@Override
	@Transactional(rollbackFor = Exception.class)
	public Result<?> delete(String idsStr) {
		List<Integer> idsList = Arrays.asList(idsStr.split(",")).stream().map(id->Integer.parseInt(id)).collect(Collectors.toList());
		int groupSize = 500; // 每个组的最大大小1000
		List<List<Integer>> idsGroups = new ArrayList<>();
		if(idsList.size() > groupSize){
			for (int i = 0; i < idsList.size(); i += groupSize) {
				List<Integer> group = idsList.stream().skip(i).limit(groupSize).collect(Collectors.toList());
				idsGroups.add(group);
			}
			for (List<Integer> ids : idsGroups) {
				deleteSpecialLineReportVoDir(ids);
				specialLineReportDao.deleteByIds(ids);
			}
		}else{
			deleteSpecialLineReportVoDir(idsList);
			specialLineReportDao.deleteByIds(idsList);
		}
		LogContent data = new LogContent();
		data.setId(idsStr);
		return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
	}

	/**
	 * 删除报表文件目录
	 * @param ids
	 */
	private void deleteSpecialLineReportVoDir(List<Integer> ids) {
		if (!CollectionUtils.isEmpty(ids)) {
			List<SpecialLineReportVo> specialLineReports = specialLineReportDao.findSpecialLineReportByIds(ids);
			if (!CollectionUtils.isEmpty(specialLineReports)) {
				specialLineReports.forEach(item -> {
					if (null != item.getType()) {
						String deleteFilePath = specialLineReportPath + categorizePaths[item.getType()]+File.separator + item.getFileTimeStamp();
						File deleteFilePathDir = new File(deleteFilePath);
						if (deleteFilePathDir.exists() && deleteFilePathDir.isDirectory()) {
							// 递归删除目录下的所有文件
							FileUtils.deleteDirectory(deleteFilePathDir);
						}
					}
				});
			}
		}
	}


	@Override
	public Result<?> checkMonitoringReportParam(SpecialLineReport specialLineReport) {
		if(StringUtils.isBlank(specialLineReport.getName())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.nameIsEmpty"));
		}
		if (StringUtils.isNotBlank(specialLineReport.getName())) {
			ResultCk result = CheckUtil.checkStringLength(specialLineReport.getName(), 50);
			if (!result.isSuccess()) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.name").concat(result.getMsg()));
			}
		}
		if(null == specialLineReport.getOrgId()){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.orgIsEmpty"));
		}
		if(StringUtils.isBlank(specialLineReport.getGroupIds())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.groupIsEmpty"));
		}
		if(StringUtils.isBlank(specialLineReport.getCustomerName())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.customerName"));
		}
		if (StringUtils.isNotBlank(specialLineReport.getCustomerName())) {
			ResultCk result = CheckUtil.checkStringLength(specialLineReport.getCustomerName(), 50);
			if (!result.isSuccess()) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.customerNameIsEmpty").concat(result.getMsg()));
			}
		}
		if(StringUtils.isBlank(specialLineReport.getReportProvider())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.reportProvider"));
		}
		if (StringUtils.isNotBlank(specialLineReport.getReportProvider())) {
			ResultCk result = CheckUtil.checkStringLength(specialLineReport.getReportProvider(), 50);
			if (!result.isSuccess()) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.reportProviderIsEmpty").concat(result.getMsg()));
			}
		}
		String startTime = specialLineReport.getStartTime();
		String endTime = specialLineReport.getEndTime();
		if (StringUtils.isBlank(startTime)) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterStart"));
		}
		if (StringUtils.isBlank(endTime)) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterEnd"));
		}
		Date start = DateUtil.str2DateTime(startTime, "yyyy-MM-dd");
		Date end = DateUtil.str2DateTime(endTime, "yyyy-MM-dd");
		if (start == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCST"));
		}
		if (end == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCET"));
		}
		if (start.compareTo(end) > 0) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.TSTCBGTTET"));
		}
		if (DateUtil.getDiffDays(start, end) > 91) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.STAETSAOAW92"));
		}
////      距离当前不能超过90天
//		if (DateUtil.getDiffDays(start, new Date()) > FIGURE_90) {
//			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.TSTIOATBEW9DOTCT"));
//		}

		return new Result<>(MessageEnum.SUCCESS);
	}

	@Override
	public Result<?> checkParam(SpecialLineReport specialLineReport) {
		if(StringUtils.isBlank(specialLineReport.getName())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.nameIsEmpty"));
		}
		if (StringUtils.isNotBlank(specialLineReport.getName())) {
			ResultCk result = CheckUtil.checkStringLength(specialLineReport.getName(), 50);
			if (!result.isSuccess()) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.name").concat(result.getMsg()));
			}
		}
		if(null == specialLineReport.getOrgId()){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.orgIsEmpty"));
		}
		if(StringUtils.isBlank(specialLineReport.getGroupIds())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.groupIsEmpty"));
		}
		String startTime = specialLineReport.getStartTime();
		String endTime = specialLineReport.getEndTime();
		if (StringUtils.isBlank(startTime)) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterStart"));
		}
		if (StringUtils.isBlank(endTime)) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterEnd"));
		}
		Date start = DateUtil.str2DateTime(startTime, "yyyy-MM-dd");
		Date end = DateUtil.str2DateTime(endTime, "yyyy-MM-dd");
		if (start == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCST"));
		}
		if (end == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCET"));
		}
		if (start.compareTo(end) > 0) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.TSTCBGTTET"));
		}
		if (DateUtil.getDiffDays(start, end) > 91) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.STAETSAOAW92"));
		}

		return new Result<>(MessageEnum.SUCCESS);
	}

	@Override
	public Result<?> checkQuarterlyInspectionStatisticsParam(SpecialLineReport specialLineReport) {
		if(StringUtils.isBlank(specialLineReport.getName())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.nameIsEmpty"));
		}
		if (StringUtils.isNotBlank(specialLineReport.getName())) {
			ResultCk result = CheckUtil.checkStringLength(specialLineReport.getName(), 50);
			if (!result.isSuccess()) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.name").concat(result.getMsg()));
			}
		}
		if(null == specialLineReport.getOrgId()){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.orgIsEmpty"));
		}
		if(StringUtils.isBlank(specialLineReport.getGroupIds())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.groupIsEmpty"));
		}
		String startTime = specialLineReport.getStartTime();
		String endTime = specialLineReport.getEndTime();
		if (StringUtils.isBlank(startTime)) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterStart"));
		}
		if (StringUtils.isBlank(endTime)) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterEnd"));
		}
		Date start = DateUtil.str2DateTime(startTime, "yyyy-MM-dd");
		Date end = DateUtil.str2DateTime(endTime, "yyyy-MM-dd");
		if (start == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCST"));
		}
		if (end == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCET"));
		}
		if (start.compareTo(end) > 0) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.TSTCBGTTET"));
		}
		/*if (DateUtil.getDiffDays(start, end) > 91) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.STAETSAOAW92"));
		}*/

		return new Result<>(MessageEnum.SUCCESS);
	}

	@Override
	public Result<?> checkSpecialLineReportQueryParam(SpecialLineReportQuery specialLineReportQuery) {

		String startTime = specialLineReportQuery.getStartTime();
		String endTime = specialLineReportQuery.getEndTime();

		if(StringUtils.isNotBlank(startTime) && StringUtils.isNotBlank(endTime)){
			Date start = DateUtil.str2DateTime(startTime, "yyyy-MM-dd");
			Date end = DateUtil.str2DateTime(endTime, "yyyy-MM-dd");
			if (start == null) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCST"));
			}
			if (end == null) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCET"));
			}
			if (start.compareTo(end) > 0) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.TSTCBGTTET"));
			}
			if (DateUtil.getDiffDays(start, end) > 61) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.STAETSAOAW92"));
			}
		}
		return new Result<>(MessageEnum.SUCCESS);
	}

	@Override
	public Result<?> checkLowOverLimitParam(SpecialLineReport specialLineReport) {
		if(StringUtils.isBlank(specialLineReport.getName())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.nameIsEmpty"));
		}
		if (StringUtils.isNotBlank(specialLineReport.getName())) {
			ResultCk result = CheckUtil.checkStringLength(specialLineReport.getName(), 50);
			if (!result.isSuccess()) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.name").concat(result.getMsg()));
			}
		}
		if(null == specialLineReport.getOrgId()){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.orgIsEmpty"));
		}
//		if(StringUtils.isBlank(specialLineReport.getGroupIds())){
//			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.groupIsEmpty"));
//		}
		if(StringUtils.isBlank(specialLineReport.getStatisticalDimension())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.statisticalDimensionIsEmpty"));
		}
		String startTime = specialLineReport.getStartTime();
		String endTime = specialLineReport.getEndTime();
		if (StringUtils.isBlank(startTime)) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterStart"));
		}
		if (StringUtils.isBlank(endTime)) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterEnd"));
		}
		Date start = DateUtil.str2DateTime(startTime, "yyyy-MM-dd");
		Date end = DateUtil.str2DateTime(endTime, "yyyy-MM-dd");
		if (start == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCST"));
		}
		if (end == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCET"));
		}
		if (start.compareTo(end) > 0) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.TSTCBGTTET"));
		}
		if (DateUtil.getDiffDays(start, end) > 91) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("speciallinereport.STAETSAOAW92"));
		}

		return new Result<>(MessageEnum.SUCCESS);
	}


}
