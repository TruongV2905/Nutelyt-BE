package com.nqt.nutelyt_be.utils;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.SortDirection;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.PageRequest;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PageUtilTest {
    @Test
    void createsAscendingPageableWithSortOverride() {
        PageRequest request = PageRequest.builder()
                .page(2)
                .size(25)
                .direction(SortDirection.ASC)
                .build();

        Pageable pageable = PageUtil.createPageable(request, "displayOrder");

        assertEquals(2, pageable.getPageNumber());
        assertEquals(25, pageable.getPageSize());
        assertEquals(Sort.Direction.ASC, pageable.getSort().getOrderFor("displayOrder").getDirection());
    }

    @Test
    void rejectsNegativePage() {
        PageRequest request = PageRequest.builder().page(-1).build();

        GlobalException exception = assertThrows(
                GlobalException.class,
                () -> PageUtil.createPageable(request)
        );

        assertEquals(ErrorCode.DATA_INVALID, exception.getErrorCode());
        assertEquals("Page must be greater than or equal to 0", exception.getMessage());
    }
}
