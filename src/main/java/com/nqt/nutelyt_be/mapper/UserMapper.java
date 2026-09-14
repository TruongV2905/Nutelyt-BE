package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.User;
import com.nqt.nutelyt_be.model.request.RegisterRequest;
import com.nqt.nutelyt_be.model.request.UserRequest;
import com.nqt.nutelyt_be.model.response.UserResponse;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring")
public interface UserMapper {



    User toEntity(RegisterRequest request);




    UserResponse toResponse(User user);

    //update
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    //nullValuePropertyMappingStrategy là khi update những fields cần thay đổi sẽ bị thay đổi còn những fields còn lại thì bỏ qua
    User updateEntity (UserRequest request, @MappingTarget User user);
}
