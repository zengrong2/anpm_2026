package com.wdkj.plugs.home.dao.click;

import com.wdkj.plugs.model.bo.HomeQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * @ClassName IHomeClickRelayDao
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/11/9 14:43
 */
@Mapper
@Repository
public interface IHomeClickRelayDao {
    Integer getBrokenOrDegradTaskNum(@Param("homeQuery") HomeQuery homeQuery,@Param("snmps") List<Integer> snmps, @Param("eventType")Integer eventType);

}
