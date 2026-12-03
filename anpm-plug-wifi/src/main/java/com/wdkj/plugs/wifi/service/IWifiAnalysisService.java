package com.wdkj.plugs.wifi.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.WifiAnalysisPageQuery;
import com.wdkj.plugs.model.bo.WifiAnalysisProportionQuery;
import com.wdkj.plugs.model.po.WifiAnalysisBatchDelete;
import com.wdkj.plugs.model.po.WifiReportRecordInfo;
import com.wdkj.plugs.wifi.vo.WifiAnalysisVO;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/15
 * 描述：
 */
public interface IWifiAnalysisService {

    /***
     *  查询wifi检测报告详情记录列表 (排序数据)
     * @param user
     * @param req
     */
    PageList<WifiAnalysisVO> pageSortList(User user, WifiAnalysisPageQuery req) throws Exception;

    List findWifiRecordProportion(User user, WifiAnalysisProportionQuery req) throws Exception;

    @Deprecated
    void updateWifi();

    List<WifiReportRecordInfo> findById(Integer id, String uuid);

    List<DataTable> queryDataTable();

    List<DataTable> queryDataTableEn();

    void delete(Integer id, String uuid);

    void batchDelete(List<WifiAnalysisBatchDelete> list);
}
