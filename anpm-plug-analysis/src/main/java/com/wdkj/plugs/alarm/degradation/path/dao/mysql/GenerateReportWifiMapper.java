package com.wdkj.plugs.alarm.degradation.path.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.model.bo.GenerateReportQuery;
import com.wdkj.plugs.model.po.WifiCheckReportDetailsPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/15
 * 描述：
 */
@Mapper
public interface GenerateReportWifiMapper {
    /***
     * 查询总条数
     * @author zxq(956607644 @ qq.com)
     * @date 2023/8/15 10:52
     * @param query 查询条件
     * @param orgIds 机构
     * @return int
     */
    int countBySelective(@Param("query") GenerateReportQuery query, @Param("orgIds") List<Integer> orgIds);

    /***
     *
     * @author zxq(956607644 @ qq.com)
     * @date 2023/8/15 10:52
     * @param query 查询条件
     *@param orgIds 机构
     * @param pageBounds 分页对象
     * @return com.github.miemiedev.mybatis.paginator.domain.PageList<com.wdkj.plugs.model.po.WifiCheckReportDetailsPO>
     */
    PageList<WifiCheckReportDetailsPO> selectExtDateBySelective(@Param("query") GenerateReportQuery query, @Param("orgIds") List<Integer> orgIds, PageBounds pageBounds);

    /**
     * 根据配置参数键值类别获取参数列表
     */
    List<DataTable> getParamListByKey(@Param("key") String key);
}
