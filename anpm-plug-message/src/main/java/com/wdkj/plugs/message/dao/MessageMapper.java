package com.wdkj.plugs.message.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.MessageQuery;
import com.wdkj.plugs.model.po.MessagePo;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface MessageMapper {

	MessagePo selectByPrimaryKey(Integer id);

    PageList<MessagePo> queryByPage(@Param("orgIds") List<Integer> orgIds,
									@Param("userId") Integer userId,
									@Param("messageQuery") MessageQuery messageQuery, PageBounds pageBounds);

	List<MessagePo> queryByMapPage(@Param("orgIds") List<Integer> orgIds,
									@Param("userId") Integer userId,
									@Param("messageQuery") MessageQuery messageQuery,@Param("pageSize")Integer pageSize,@Param("pageStart")Integer pageStart);

	void delete(@Param("idList")List<Integer> idList);

	void resend(@Param("id")String id);

	Long queryByMapPageTotalNum(@Param("orgIds") List<Integer> orgIds,
								@Param("userId") Integer userId,
								@Param("messageQuery") MessageQuery messageQuery);
}