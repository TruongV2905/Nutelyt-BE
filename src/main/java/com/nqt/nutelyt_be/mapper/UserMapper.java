package com.nqt.nutelyt_be.mapper;

import com.nqt.nutelyt_be.entity.User;
import com.nqt.nutelyt_be.constant.Gender;
import com.nqt.nutelyt_be.model.request.RegisterRequest;
import com.nqt.nutelyt_be.model.request.UserRequest;
import com.nqt.nutelyt_be.model.response.UserResponse;
import com.nqt.nutelyt_be.model.response.AdminUserResponse;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.Locale;

@Mapper(componentModel = "spring")
public interface UserMapper {

    AdminUserResponse toAdminResponse(User user);



    @Mapping(target = "gender", source = "gender", qualifiedByName = "genderFromString")
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "code", ignore = true)
    @Mapping(target = "avatarUrl", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "role", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "healthProfile", ignore = true)
    User toEntity(RegisterRequest request);




    @Mapping(target = "accessToken", ignore = true)
    UserResponse toResponse(User user);

    //update
    @BeanMapping(
            nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
            ignoreByDefault = true
    )
    //nullValuePropertyMappingStrategy là khi update những fields cần thay đổi sẽ bị thay đổi còn những fields còn lại thì bỏ qua
    User updateEntity(UserRequest request, @MappingTarget User user);

    @Named("genderFromString")
    default Gender genderFromString(String gender) {
        if (gender == null) {
            return null;
        }
        return Gender.valueOf(gender.trim().toUpperCase(Locale.ROOT));
    }
}
