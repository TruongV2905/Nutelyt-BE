package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.MembershipOrder;
import com.nqt.nutelyt_be.model.response.MembershipOrderResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface MembershipOrderMapper {
    @Mapping(target = "paymentInstruction", ignore = true)
    MembershipOrderResponse toResponse(MembershipOrder order);
}
