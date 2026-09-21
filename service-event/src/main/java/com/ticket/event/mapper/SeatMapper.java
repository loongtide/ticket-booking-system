package com.ticket.event.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ticket.event.entity.Seat;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@SuppressWarnings("SqlNoDataSourceInspection")
@Mapper
public interface SeatMapper extends BaseMapper<Seat> {

    /**
     * 乐观锁批量锁定座位：只锁 status=0 的座位，同时处理锁过期重新抢的情况
     * 返回实际锁定行数，用于判断是否全部成功
     */
    @Update("<script>" +
            "UPDATE t_seat SET status = 1, lock_expire_time = #{expireTime} " +
            "WHERE id IN " +
            "<foreach collection='seatIds' item='id' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            " AND (status = 0 OR (status = 1 AND lock_expire_time &lt; NOW()))" +
            "</script>")
    int batchLockSeats(@Param("seatIds") List<Long> seatIds, @Param("expireTime") LocalDateTime expireTime);
}
