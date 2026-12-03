package com.wdkj.plugs.messageconfig.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.po.MessageConfig;
import com.wdkj.plugs.model.po.MessageConfigCondition;
import com.wdkj.plugs.model.vo.VMessageDialConfig;
import com.wdkj.plugs.model.vo.VMessageGroup;
import com.wdkj.plugs.model.vo.VMessageSnmpDev;
import com.wdkj.plugs.model.vo.VMessageUser;

import java.util.List;
import java.util.Map;

/**
 * @ClassName IPathTopoService
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:11
 */
public interface IMessageConfigService {

    void addMessageConfig(MessageConfig messageConfig, String condition)throws Exception;

    void deleteMessageConfig(String ids);

    void updateState(String ids, Integer status);

    void validatedCondition(List<MessageConfigCondition> conditionList) throws Exception;

    PageList<VMessageUser> getUserList(List<Integer> orgIds, Integer creatorId, Integer orgId, String keywords, Integer pageNo, Integer pageSize);

    Map<String, Object> getMsgConfigById(Integer id,List<Integer> orgIds, Integer creatorId);

    PageList<MessageConfig> getMsgConfigList(String keywords, Integer pageNo, Integer pageSize, List<Integer> orgIds, Integer creatorId);

    void update(MessageConfig messageConfig, String condition)throws Exception;

    PageList<VMessageGroup> getGroupPulldown(String keywords, List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize);

    PageList<VMessageDialConfig> getDialPulldown(Integer taskType, Integer configType, String keywords, List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize);

    PageList<VMessageSnmpDev> getSnmpPulldown(String keywords, List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize, Integer orgId);

    List<MessageConfig> getByIds(String ids);

    MessageConfig getMsgById(Integer id);

    List<MessageConfig> checkPushUser(String pushToUser,Integer id) throws ServiceException;
}
