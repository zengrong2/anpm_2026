package com.wdkj.plugs.nodequality.service;

import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.model.bo.NodeQualityEventListQuery;
import com.wdkj.plugs.model.vo.VTaskNodeQualityTargetNumberInfo;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/7/2
 * 描述：
 */
public interface INodeQualityTargetNumberService {

    MyPage<VTaskNodeQualityTargetNumberInfo> getTaskEventList(NodeQualityEventListQuery nodeQualityEventListQuery);

    void exportTaskEventList(NodeQualityEventListQuery nodeQualityEventListQuery, HttpServletResponse response) throws IOException ;
}
