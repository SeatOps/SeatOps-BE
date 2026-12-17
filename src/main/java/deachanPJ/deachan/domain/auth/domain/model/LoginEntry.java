package deachanPJ.deachan.domain.auth.domain.model;

import deachanPJ.deachan.global.security.Role;

/** 어느 로그인 화면으로 들어왔나. */
public enum LoginEntry {
    STUDENT,
    ADMIN;

    /** 학생은 학생 화면으로만, 학원 관리자와 슈퍼어드민은 관리자 화면으로만 들어올 수 있다. */
    public boolean accepts(Role role) {
        return (this == STUDENT) == (role == Role.STUDENT);
    }
}
