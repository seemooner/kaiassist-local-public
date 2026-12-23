package io.github.seemooner.kaiassistlocal;

public final class ServiceOwnerTest {
    public static void main(String[] args) {
        ServiceOwner owner = new ServiceOwner();
        Object old = new Object(), next = new Object();
        assert !owner.release(old);
        owner.bind(old);
        assert owner.owns(old);
        owner.bind(next);
        assert !owner.owns(old);
        assert !owner.release(old);
        assert owner.owns(next);
        assert owner.release(next);
        assert !owner.release(next);
        assert !owner.owns(next);
        assert RecoveryPolicy.unverified(true,-1,8,false,true);
        assert RecoveryPolicy.unverified(true,8,-1,false,true);
        assert !RecoveryPolicy.unverified(true,8,8,false,true);
        assert !RecoveryPolicy.unverified(false,8,-1,false,true);
        assert !RecoveryPolicy.unverified(true,-1,-1,true,true);
        assert !RecoveryPolicy.unverified(true,-1,-1,false,false);
        System.out.println("Service ownership and cold start safeguards passed");
    }
}
