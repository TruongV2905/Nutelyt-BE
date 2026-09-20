package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.mapper.UserMapper;
import com.nqt.nutelyt_be.repository.UserRepository;
import com.nqt.nutelyt_be.service.interfaces.IUser;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.specification.UserSpecification;
import com.nqt.nutelyt_be.utils.PageUtil;
import org.springframework.data.domain.Sort;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(
        makeFinal = true,
        level = AccessLevel.PRIVATE
)
public class UserService
        implements IUser {

    UserRepository userRepository;

    UserMapper userMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> getAll(AdminUserPageRequest request) {
        if (request == null || request.getSize() > 100 || request.getSortBy() == null
                || !Set.of("createdAt", "updatedAt", "email", "fullName", "code", "status", "role")
                .contains(request.getSortBy())
                || (request.getSearch() != null && request.getSearch().length() > 100)) {
            throw new GlobalException(ErrorCode.DATA_INVALID);
        }
        var page = PageUtil.createPageable(request);
        var stablePage = org.springframework.data.domain.PageRequest.of(page.getPageNumber(), page.getPageSize(),
                page.getSort().and(Sort.by("id")));
        return PageResponse.fromPage(userRepository.findAll(UserSpecification.filter(request), stablePage)
                .map(userMapper::toAdminResponse));
    }

    @Override
    @Transactional
    public AdminUserResponse updateStatus(UUID id, UserStatusRequest request) {
        if (request == null || request.status() == null) throw new GlobalException(ErrorCode.DATA_INVALID);
        var user = userRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, "User not found"));
        if (user.getRole() != Role.CLIENT) {
            throw new GlobalException(ErrorCode.CONFLICT, "Only CLIENT account status can be changed");
        }
        if (user.getStatus() != request.status()) {
            user.setStatus(request.status());
            userRepository.saveAndFlush(user);
        }
        return userMapper.toAdminResponse(user);
    }
}
