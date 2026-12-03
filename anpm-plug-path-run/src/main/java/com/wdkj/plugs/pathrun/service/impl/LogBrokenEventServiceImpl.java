package com.wdkj.plugs.pathrun.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.LogBrokenEventICBCQuery;
import com.wdkj.plugs.model.vo.VBrokenEventNumber;
import com.wdkj.plugs.model.vo.VLogBrokenEventLink;
import com.wdkj.plugs.pathrun.dao.mysql.ILogBrokenEventDao;
import com.wdkj.plugs.pathrun.service.ILogBrokenEventService;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;


@Service
public class LogBrokenEventServiceImpl implements ILogBrokenEventService {
	@Autowired
	private LocaleMessage localeMessage;
    @Autowired
    private  ILogBrokenEventDao logBrokenEventMapper;
    @Autowired
	private RestTemplate restTemplate;
	
	@Value(value = "${anpm.service.address:127.0.0.1}")
    private String serviceUrl;

	@Override
	public List<VBrokenEventNumber> getBrokenEventLinkNumberIcbc(List<Integer> orgIds,
			LogBrokenEventICBCQuery brokenEventICBCQuery) {
		return logBrokenEventMapper.getBrokenEventLinkNumberIcbc(orgIds,brokenEventICBCQuery);
	}

	@Override
	public PageList<VLogBrokenEventLink> getBrokenEventICBCList(List<Integer> orgIds,
			LogBrokenEventICBCQuery brokenEventICBCQuery, Integer pageNo, Integer pageSize) {
		if(BROKEN_COUNT.equals(brokenEventICBCQuery.getFieldName())) {
			brokenEventICBCQuery.setFieldName("broken_count");
		}else if(AVERAGE_TIME.equals(brokenEventICBCQuery.getFieldName())){
			brokenEventICBCQuery.setFieldName("average_time");
		}else if(DURATION_OF_TIME.equals(brokenEventICBCQuery.getFieldName())){
			brokenEventICBCQuery.setFieldName("duration_of_time");
		}
		PageBounds pageBounds = new PageBounds(pageNo, pageSize);
		PageList<VLogBrokenEventLink> pageList = (PageList<VLogBrokenEventLink>) logBrokenEventMapper.getBrokenEventICBCList(orgIds,brokenEventICBCQuery,pageBounds);
		return pageList;
	}

	@Override
	public List<String> getCreateTitleList() {
		List<String> title = new ArrayList<>();
        title.add(localeMessage.getMessage("alarmDegradationPath.pathNumber"));
        title.add(localeMessage.getMessage("alarmDegradationPath.SourceIP"));
        title.add(localeMessage.getMessage("alarmDegradationPath.TargetIP"));
        title.add(localeMessage.getMessage("alarmDegradationPath.targetName"));

        title.add(localeMessage.getMessage("alarmDegradationPath.targetDevice"));
        title.add(localeMessage.getMessage("alarmDegradationPath.targetDevice"));
        title.add(localeMessage.getMessage("alarmDegradationPath.TDM"));
        title.add(localeMessage.getMessage("alarmDegradationPath.TargetPortNumber"));

        title.add(localeMessage.getMessage("alarmDegradationPath.mechanism"));
        title.add(localeMessage.getMessage("pathRun.LastOutageTime"));
        title.add(localeMessage.getMessage("alarmDegradationPath.state"));
        title.add(localeMessage.getMessage("analysis.CID"));
        title.add(localeMessage.getMessage("nodeQuality.CNOI"));
        title.add(localeMessage.getMessage("pathRun.AID"));
        return title;
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	@Override
	public Map<String, Map<String, String>> getDevMap() {
		ResponseEntity<Result> resBody=restTemplate.postForEntity(serviceUrl+"/snmpReat/getDevMap",null ,Result.class);
		Object obj=resBody.getBody().getData();
		Map<String, Map<String, String>> map=(Map<String, Map<String, String>>)obj;
		return map;
	}

    
}
