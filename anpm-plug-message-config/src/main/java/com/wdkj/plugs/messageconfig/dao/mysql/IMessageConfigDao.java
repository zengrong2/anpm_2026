package com.wdkj.plugs.messageconfig.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.DialTaskTime;
import com.wdkj.plugs.model.po.MessageConfig;
import com.wdkj.plugs.model.po.MessageConfigCondition;
import com.wdkj.plugs.model.po.route.DialTaskTimePo;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;

/**
 * @ClassName IPathTopoDao
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:34
 */
@Mapper
@Repository
public interface IMessageConfigDao {

    void addMessageConfig(MessageConfig messageConfig);

    void addMessageCondition(List<MessageConfigCondition> list);

    void deleteMessageConfig(@Param("ids")String ids);

    void deleteMessageCondition(@Param("ids")String ids);

    void updateState(@Param("ids") String ids,@Param("status") Integer status,@Param("date") Date date);

    PageList<VMessageUser> getUserList(@Param("orgIds")List<Integer> orgIds, @Param("creatorId") Integer creatorId, @Param("orgId") Integer orgId, @Param("keywords")String keywords, PageBounds pageBounds);

    MessageConfig getMsgConfigById(@Param("id") Integer id);

    List<MessageConfigCondition> getConByConfigId(@Param("id")Integer id);

    List<VConResult> getGroupList();

    List<VConResult> getDialConList();

    List<VRingVo> getRpingTaskList();

    List<VConResult> getSnmpDevList();

    List<VConResult> getSysGetherList();

    PageList<MessageConfig> getMsgConfigList(@Param("userIdList") List<Integer> userIdList,@Param("keywords")String keywords,@Param("orgIds") List<Integer> orgIds,@Param("creatorId") Integer creatorId, PageBounds pageBounds);

    void deleteCon(@Param("id")Integer id);

    void update(MessageConfig messageConfig);

    PageList<VMessageGroup> getGroupPulldown(@Param("keywords")String keywords, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId, PageBounds pageBounds);

    PageList<VMessageDialConfig> getDialPulldown(@Param("taskType")Integer taskType, @Param("configType")Integer configType, @Param("keywords")String keywords, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId, PageBounds pageBounds);

    PageList<VMessageSnmpDev> getSnmpPulldown(@Param("keywords") String keywords, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId,@Param("orgId") Integer orgId, PageBounds pageBounds);

    List<VConResult> getUserNameList();

    List<MessageConfig> getByIds(@Param("ids") String ids);

    List<MessageConfig> findByPushUser(@Param("userId") String userId,@Param("id") Integer id);

    void saveMessageConfigPushTime(DialTaskTime dialTaskTime);

    List<DialTaskTimePo> getDateTimes(@Param("taskIds") List<Integer> taskIds);

    DialTaskTimePo getDateTimesById(@Param("taskId")Integer taskId);

    void deleteMessageConfigPushTime(@Param("messageConfigId")Integer messageConfigId);

    void batchDeleteMessageConfigPushTime(@Param("messageConfigIds")List<Integer> messageConfigIds);
}
