package com.wdkj.plugs.alarm.degradation.path.service;


import com.wdkj.plugs.model.bo.GenerateReportQuery;

import java.util.List;

public interface GenerateReportService {

    void updateErrorStatus(Integer recordIdDoc, Integer recordIdPPT, String message);

    String generateReport(GenerateReportQuery query, List<Integer> orgIds, Integer recordIdDoc, Integer recordIdPPT);

	void updateTime(GenerateReportQuery query, List<Integer> orgIds, Integer recordIdDoc, Integer recordIdPPT);

	void deleteFiles(Integer recordIdDoc, Integer recordIdPPT);
}
