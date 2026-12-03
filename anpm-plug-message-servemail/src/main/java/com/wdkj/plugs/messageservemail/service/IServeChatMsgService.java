package com.wdkj.plugs.messageservemail.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.ServeChat;
import com.wdkj.plugs.model.po.ServeDingDing;

import java.util.List;

/**
 * @class: IServeDingDingDervice
 * @description: 钉钉服务接口
 * @author: lh
 * @create: 2023-02-08 14:33
 **/

public interface IServeChatMsgService {

    /**
     * 分页查询
     * @param orgIds
     * @param creatorId
     * @param keyWords
     * @param pageNo
     * @param pageSize
     * @return
     */
    PageList<ServeChat> list(List<Integer> orgIds, Integer creatorId, String keyWords, Integer pageNo, Integer pageSize);

    /**
     * 新增
     * @param serveChat
     * @return
     */
    int save(ServeChat serveChat) throws Exception;

    /**
     * 修改
     * @param serveChat
     * @return
     */
    int update(ServeChat serveChat) throws Exception;

    /**
     * 删除
     * @param split
     * @return
     */
    int delete(Integer[] split);

    /**
     * 根据id查询数据
     * @param id
     * @return
     */
    ServeChat getServeChat(Integer id);

}
