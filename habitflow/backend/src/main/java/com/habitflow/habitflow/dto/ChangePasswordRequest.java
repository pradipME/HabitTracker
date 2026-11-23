package com.habitflow.habitflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Password change payload with an explicit confirmation field. */
public record ChangePasswordRequest(
        @NotBlank(message = "Current password is required.")
        String currentPassword,

        @NotBlank(message = "New password is required.")
        @Size(min = 8, max = 100, message = "New password must be between 8 and 100 characters.")
        String newPassword,

        @NotBlank(message = "Please confirm the new password.")
        String confirmPassword
) {
    @JsonIgnore
    @AssertTrue(message = "New passwords do not match.")
    public boolean isConfirmed() {
        return confirmPassword != null && confirmPassword.equals(newPassword);
    }
}
