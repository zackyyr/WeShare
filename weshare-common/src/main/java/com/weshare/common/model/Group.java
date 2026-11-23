package com.weshare.common.model;

/** A student group. {@code packageId} is nullable (nothing assigned yet). */
public record Group(String id, String name, String accessCode, String packageId) {
    public Group withAccessCode(String code) {
        return new Group(id, name, code, packageId);
    }

    public Group withPackageId(String pkgId) {
        return new Group(id, name, accessCode, pkgId);
    }
}
