package com.bankpilot.profile.service;

import java.util.UUID;

public interface ProfileService {

    UUID createCustomerProfile(String name, String email, String phone);
}
