package com.wdkj.plugs.checkoutreport.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.checkoutreport.dao.mysql.CheckoutReportDao;
import com.wdkj.plugs.checkoutreport.service.ICheckoutReportService;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.bo.device.BatchNodeIpDeviceNameQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.CheckoutReportVo;
import com.wdkj.plugs.model.vo.VTrendEntity;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.TrendUrlEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import com.wdkj.plugs.utils.xss.XssUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.client.RestTemplate;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;
import static com.wdkj.plugs.utils.constant.BaseConstant.UNDERLINE;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@Service
public class CheckoutReportServiceImpl implements ICheckoutReportService {

	@Autowired
	private LocaleMessage localeMessage;

	private static Logger logger = LoggerFactory.getLogger(CheckoutReportServiceImpl.class);

	@Autowired
	private CheckoutReportDao checkoutReportDao;

	String path = "/analysis/generateReport";

	@Autowired
	private RestTemplate restTemplate;

	@Value("${anpm.service.address}")
	private String serverAddress;

	@Override
	public PageList<CheckoutReportVo> getPageList(User user, CheckoutReportQuery checkoutReportQuery, Integer pageNo, Integer pageSize) {
		PageBounds pageBounds = new PageBounds(pageNo, pageSize);
		PageList<CheckoutReportVo> pageList = checkoutReportDao.getPageList(checkoutReportQuery, pageBounds);
		for (CheckoutReportVo checkoutReportVo : pageList) {
			if (StringUtils.isNotBlank(checkoutReportVo.getFileAccessPath())) {
				int lastSlashIndex = checkoutReportVo.getFileAccessPath().lastIndexOf("\\");
				if (lastSlashIndex < 0) {
					lastSlashIndex = checkoutReportVo.getFileAccessPath().lastIndexOf("/");
				}
				if (lastSlashIndex >= 0 && lastSlashIndex < checkoutReportVo.getFileAccessPath().length() - 1) {
					String result = checkoutReportVo.getFileAccessPath().substring(lastSlashIndex + 1);
					checkoutReportVo.setFileAccessPath(result);
				}
			}
			//处理预计时间
            if(checkoutReportVo.getStatus() == 1){
                if(checkoutReportVo.getEstimatedTime() == null || checkoutReportVo.getEstimatedTime() == 0){
                    checkoutReportVo.setEstimatedTimeStr("("+localeMessage.getMessage("time.count")+")");
                } else {
                    checkoutReportVo.setEstimatedTimeStr("("+getTime(checkoutReportVo.getEstimatedTime())+")");
                }
            }
			//处理文件格式
			Integer fileFormat = checkoutReportVo.getFileFormat();
			if (null != fileFormat) {
				if (0 == fileFormat) {
					checkoutReportVo.setFileFormatName("pptx");
				} else if (1 == fileFormat) {
					checkoutReportVo.setFileFormatName("docx");
				}
			}
			//处理时间范围
			String startTime = checkoutReportVo.getStartTime();
			String endTime = checkoutReportVo.getEndTime();
			String statisticalTimeRange = "";
			if (StringUtils.isNotBlank(startTime) && StringUtils.isNotBlank(endTime)) {
				String[] startDates = startTime.split("-");
				String startDay = startDates[2].split(" ")[0];
				String[] endDates = endTime.split("-");
				String endDay = endDates[2].split(" ")[0];
				statisticalTimeRange = startDates[0] + "/" + startDates[1] + "/" + startDay + "-" + endDates[0] + "/" + endDates[1] + "/" + endDay;
			}
			checkoutReportVo.setStatisticalTimeRange(statisticalTimeRange);

		}
		return pageList;
	}

	public String getTime(Integer seconds) {
		int hours = seconds / 3600;
		int minutes = (seconds % 3600) / 60;
		if(hours > 0 || minutes > 0){
            return localeMessage.getMessage("estimated.time") + (hours > 0 ? (hours + localeMessage.getMessage("alarmDegradationPath.Hour")):"") + (minutes > 0 ? (minutes + localeMessage.getMessage("nodeQuality.minute")) : "");
        } else {
		    return "";
        }
    }

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Result<?> insert(HttpServletRequest request, CheckoutReport checkoutReport, List<Integer> orgIds) {
		LogContent data = new LogContent();
		if (StringUtils.isNotBlank(checkoutReport.getStrFileFormat())) {
			String fileFormat[] = checkoutReport.getStrFileFormat().split(",");
			Integer recordIdDoc = null;
			Integer recordIdPpt = null;
			for (int i = 0; i < fileFormat.length; i++) {
				checkoutReport.setFileFormat(Integer.parseInt(fileFormat[i]));
				checkoutReport.setCreateTime(DateUtil.formatTime(new Date()));
				checkoutReport.setStatus(1);
				checkoutReportDao.insert(checkoutReport);
				if (0 == checkoutReport.getFileFormat()) {
					recordIdPpt = checkoutReport.getId();
				} else if (1 == checkoutReport.getFileFormat()) {
					recordIdDoc = checkoutReport.getId();
				}
			}
			if (null != recordIdDoc || null != recordIdPpt) {
				GenerateReportQuery generateReportQuery = new GenerateReportQuery();
				generateReportQuery.setStartTime(DateUtil.dateToStampTwo(checkoutReport.getStartTime()));
				generateReportQuery.setEndTime(DateUtil.dateToStampTwo(checkoutReport.getEndTime()));
				generateReportQuery.setOrgId(checkoutReport.getOrgId());
				generateReportQuery.setProviderName(checkoutReport.getProvider());
				generateReportQuery.setRecordIdPpt(recordIdPpt);
				generateReportQuery.setRecordIdDoc(recordIdDoc);
				generateReportQuery.setOrgIds(orgIds);
				generateReportQuery.setReportName(checkoutReport.getName());
				if (StringUtils.isNotBlank(checkoutReport.getGroupIds())) {
					String groupIds[] = checkoutReport.getGroupIds().split(",");
					List<String> groupIdsList = Arrays.asList(groupIds);
					List<Integer> integerList = groupIdsList.stream()
							.map(Integer::parseInt)
							.collect(Collectors.toList());
					generateReportQuery.setGroupIds(integerList);
				}
				generateReport(request, generateReportQuery);
			}
			data.setId(String.valueOf(recordIdDoc) + "," + String.valueOf(recordIdPpt));
			data.setName(checkoutReport.getName());
		}
		return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
	}

	//生成报告
	private void generateReport(HttpServletRequest request, GenerateReportQuery generateReportQuery) {
		try {
			if (Objects.isNull(generateReportQuery)) {
				return;
			}
			String functionName = path;
//            HttpHeaders headers = new HttpHeaders();
//            headers.add("tokenId", request.getHeader("tokenId"));
			HttpHeaders headers = new HttpHeaders();
//            headers.set("Accept-Language",LanguageUnits.getLocale().getLanguage());
			headers.set("Accept-Language", request.getHeader("Accept-Language"));
//            LanguageEnum languageEnum = LanguageUnits.getDefaultLocaleEnum();
//            if(languageEnum.getCode() == 2){
//                headers.set("Accept-Language","en");
//            }
			HttpEntity<Object> entity = new HttpEntity<>(generateReportQuery, headers);
			Result result = restTemplate.postForObject(serverAddress + functionName, entity, Result.class);
			if (result == null || (result.getCode() != MessageEnum.SUCCESS.code())) {
				return;
			}
			Object dataObj = result.getData();
			if (Objects.isNull(dataObj)) {
				return;
			}
		} catch (Exception ee) {
			logger.error("生成报告异常：={}", ee.getMessage(), ee);
		}
	}

	private Object data(Result result) {
		if (Objects.isNull(result)) {
			return null;
		}
		if (MessageEnum.SUCCESS.code() != result.getCode()) {
			return null;
		}
		Object dataObj = result.getData();
		if (Objects.isNull(dataObj)) {
			return null;
		}
		return dataObj;
	}

	@Override
	public Result<?> checkParam(CheckoutReport checkoutReport) {
		if (checkoutReport.getOrgId() == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.EICBE"));
		}
		Org org = checkoutReportDao.getOrgById(checkoutReport.getOrgId());
		if (org == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.PETCO"));
		}

		String fileFormat = checkoutReport.getStrFileFormat();
		if (StringUtils.isNotBlank(fileFormat)) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.FFCBE"));
		}
		String startTime = checkoutReport.getStartTime();
		String endTime = checkoutReport.getEndTime();
		if (StringUtils.isBlank(startTime)) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterStart"));
		}
		if (StringUtils.isBlank(endTime)) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterEnd"));
		}
		Date start = DateUtil.str2DateTime(startTime, "yyyy-MM-dd HH:mm:ss");
		Date end = DateUtil.str2DateTime(endTime, "yyyy-MM-dd HH:mm:ss");
		if (start == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCST"));
		}
		if (end == null) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCET"));
		}
		if (start.compareTo(end) > 0) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.TSTCBGTTET"));
		}
       /* if (DateUtil.getDiffDays(start, end) > FIGURE_90) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.STAETSAOAW9D"));
        }
//           距离当前不能超过90天
        if (DateUtil.getDiffDays(start, new Date()) > FIGURE_90) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.TSTIOATBEW9DOTCT"));
        }*/

		ResultCk result = CheckUtil.checkStringLength(checkoutReport.getName(), 200);
		if (!result.isSuccess()) {
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.ReportName").concat(result.getMsg()));
		}
		String remark = checkoutReport.getRemarks();
		if (StringUtils.isNotBlank(remark)) {
			result = CheckUtil.checkStringLength(remark, 200);
			if (!result.isSuccess()) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.Remark").concat(result.getMsg()));
			}
		}
		checkoutReport.setRemarks(XssUtils.clean(remark));
		String reportProvider = checkoutReport.getProvider();
		if (StringUtils.isNotBlank(reportProvider)) {
			result = CheckUtil.checkStringLength(reportProvider, 100);
			if (!result.isSuccess()) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.ReportProvider").concat(result.getMsg()));
			}
			checkoutReport.setProvider(XssUtils.clean(reportProvider));
		}
		return new Result<>(MessageEnum.SUCCESS);
	}

	@Override
	public Map<String, Object> queryDataById(Integer id) {
		return checkoutReportDao.queryDataById(id);
	}

	@Override
	public CheckoutReportVo getCheckoutReportVoByIds(Integer id) {
		return checkoutReportDao.getCheckoutReportVoByIds(id);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Result<?> delete(String ids, User user) {
		String[] arr = ids.split(",");
		List<Integer> listIds = new ArrayList<>();
		for (String id : arr) {
			int idNum = Integer.parseInt(id);
			listIds.add(idNum);
		}
		LogContent data = new LogContent();
		data.setId(ids);
		// 删除
		if (!CollectionUtils.isEmpty(listIds)) {
			checkoutReportDao.deleteByIds(listIds);
		}
		return new Result<>(MessageEnum.SUCCESS_DETELE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
	}

}
