package com.wdkj.plugs.home.dao.click;

import com.wdkj.plugs.model.bo.HomeQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * @ClassName IHomeClickDao
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/11/9 14:42
 */
@Mapper
@Repository
public interface IHomeClickDao {
    Integer getBrokenOrDegradTaskNum(@Param("homeQuery") HomeQuery homeQuery, @Param("tasks")List<Integer> tasks, @Param("eventType")Integer eventType);
}
