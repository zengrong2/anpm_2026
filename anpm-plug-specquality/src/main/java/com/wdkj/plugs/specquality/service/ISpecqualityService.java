package com.wdkj.plugs.specquality.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.SpecqualityEventListQuery;
import com.wdkj.plugs.model.bo.SpecqualityListQuery;
import com.wdkj.plugs.model.bo.SpecqualityQuery;
import com.wdkj.plugs.model.bo.SpecqualityTopQuery;
import com.wdkj.plugs.model.vo.*;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.text.ParseException;
import java.util.List;

/**
 * 专线质差分析业务接口
 *
 * @author WuJuncheng
 * @date 2021/08/03
 */
public interface ISpecqualityService {
    /**
     * 获取专线统计数据
     *
     *
     * @param user
     * @param specqualityQuery 专线质差分析请求对象
     * @return 专线统计数据响应对象
     */
    @Deprecated
    VSpecqualityNumStatistic getSpecNumStatistic(User user, SpecqualityQuery specqualityQuery);

    /**
     * 中断TOP
     *
     *
     * @param user
     * @param specqualityQuery 专线质差分析请求对象
     * @return 中断TOP数据响应对象
     */
    @Deprecated
    List<VSpecqualityAnalysisTop> getBrokenSpecTop(User user, SpecqualityQuery specqualityQuery) throws ParseException;

    /**
     * 劣化TOP
     *
     *
     * @param user 当前用户
     * @param specqualityQuery 专线质差分析请求对象
     * @return 劣化TOP数据响应对象
     */
    @Deprecated
    List<VSpecqualityAnalysisTop> getDegradationSpecTop(User user, SpecqualityQuery specqualityQuery) throws ParseException ;

    /**
     * 专线分析列表
     *
     * @param user                 当前用户
     * @param specqualityListQuery 专线质差分析列表请求对象
     * @return 中断TOP数据响应对象
     */
    VSpecqualityQualityMap getSpecAnalysisList(User user, SpecqualityListQuery specqualityListQuery) throws ParseException;

    /**
     * 专线分析列表导出
     *
     * @param user                 当前用户
     * @param specqualityListQuery 专线质差分析列表请求对象
     * @return 中断TOP数据响应对象
     */
    void exportSpecAnalysisList(User user, HttpServletResponse response, SpecqualityEventListQuery specqualityListQuery) throws ParseException, IOException;

    /**
     * 导出专线分析列表数据
     *
     * @param specqualityListQuery 专线质差分析列表请求对象
     */
    void exportSpecAnalysis(SpecqualityListQuery specqualityListQuery);

    /**
     * 专线分析事件列表
     *
     *
     * @param user
     * @param specEventListQuery 线质差分析事件/故障列表请求对象
     * @return 专线分析事件列表数据响应对象
     */
    PageList<VSpecqualityEventInfo> getSpecEventList(User user, SpecqualityEventListQuery specEventListQuery);
}
