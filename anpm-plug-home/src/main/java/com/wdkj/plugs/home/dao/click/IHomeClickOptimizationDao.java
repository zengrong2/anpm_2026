package com.wdkj.plugs.home.dao.click;

import com.wdkj.plugs.model.bo.HomeQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * @ClassName IHomeClickOptimizationDao
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/11/9 14:43
 */
@Mapper
@Repository
public interface IHomeClickOptimizationDao {
    Integer getFaultDegradationSpecNum(@Param("specialIds") List<Integer> specialIds,@Param("homeQuery") HomeQuery homeQuery);

    Integer getFaultBrokenSpecNum(@Param("specialIds") List<Integer> specialIds,@Param("homeQuery") HomeQuery homeQuery);

    Integer getFaultErrorSpecNum(@Param("specialIds") List<Integer> specialIds,@Param("homeQuery") HomeQuery homeQuery);
}
