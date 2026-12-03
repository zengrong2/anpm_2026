package com.wdkj.plugs.netdiscover.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.NetDataDiscoverQuery;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.NetDataDiscover;
import com.wdkj.plugs.model.po.NetDataDiscoverChangesRecord;
import com.wdkj.plugs.model.to.NetDataDiscoverResult;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;

/**
 * @author xiewenjie
 * @date 2022/4/26
 */
public interface INetDataDiscoverService {

    /**
     * 查询发现数据列表
     *
     * @return 操作记录数
     */
    PageList<NetDataDiscoverResult> getPageList(NetDataDiscoverQuery discover, Integer pageNo, Integer pageSize,Integer creatorId);
    /**
     * 修改发现数据
     *
     */
    Result update(NetDataDiscover netDataDiscover,User user);
    /**
     * 创建任务
     *
     */
    Result createTask(NetDataDiscover netDataDiscover,User user);
    /**
     * 创建任务
     *
     */
    Result createTasks(List<NetDataDiscover> netDataDiscovers,User user);
    /**
     * 查询详情
     *
     */
    Map<String,String> queryDataById(Integer id);
    /**
     * 删除数据
     *
     */
    Result delete(String ids);
    /**
     * 发现规则下拉
     *
     */
    List<NetDataDiscoverResult> queryRuleDiscover(User user);

    Result<?> validationFlag( List<Integer> ids);

    /**
     * 创建任务数据有效性验证
     * @param netDataDiscover
     * @param b
     * @param user
     * @return
     */
    Result<?> createTaskValidationFlag(NetDataDiscover netDataDiscover, boolean b, User user);

    /**
     * 修改数据有效性验证
     * @param netDataDiscover
     * @param b
     * @param user
     * @return
     */
    Result<?> updateValidationFlag(NetDataDiscover netDataDiscover, boolean b, User user);

    Group findGroupData(Integer groupId);

    NetDataDiscover findById(Integer id);

    PageList<NetDataDiscoverChangesRecord> discoverChangesRecordList(User user, Integer netDataDiscoverId, Integer pageNo, Integer pageSize);

    void excelExport(NetDataDiscoverQuery netDataDiscoverQuery, HttpServletResponse response, HttpServletRequest request, Integer creatorId);

    Result<?> batchCreateTaskValidationFlag(NetDataDiscover netDataDiscover, boolean b, User user);
    /**
     * 批量创建任务
     *
     */
    Result batchCreateTask(NetDataDiscover netDataDiscover,User user);
}
