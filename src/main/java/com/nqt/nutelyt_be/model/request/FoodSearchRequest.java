package com.nqt.nutelyt_be.model.request;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.FoodType;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import com.nqt.nutelyt_be.constant.SortDirection;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FoodSearchRequest extends PageRequest {
    @Override
    @Min(value = 0, message = ErrorCode.Key.DATA_INVALID)
    public int getPage() { return super.getPage(); }

    @Override
    @Min(value = 1, message = ErrorCode.Key.DATA_INVALID)
    @Max(value = 100, message = ErrorCode.Key.DATA_INVALID)
    public int getSize() { return super.getSize(); }

    @Override
    @Size(max = 255, message = ErrorCode.Key.DATA_INVALID)
    public String getSearch() { return super.getSearch(); }

    @Override
    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    @Pattern(regexp = "name|type|category|createdAt|updatedAt", message = ErrorCode.Key.DATA_INVALID)
    public String getSortBy() { return super.getSortBy(); }

    @Override
    @NotNull(message = ErrorCode.Key.DATA_INVALID)
    public SortDirection getDirection() { return super.getDirection(); }

    private FoodType type;

    @Size(max = 150, message = ErrorCode.Key.DATA_INVALID)
    private String category;
}
