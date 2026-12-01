package com.chubb.claims.claims_service;

import com.chubb.claims.claims_service.api.SubmitClaimRequest;
import com.chubb.claims.claims_service.domain.Claim;
import com.chubb.claims.claims_service.domain.ClaimConflictException;
import com.chubb.claims.claims_service.domain.ClaimStatus;
import com.chubb.claims.claims_service.domain.ClaimType;
import com.chubb.claims.claims_service.repository.ClaimRepository;
import com.chubb.claims.claims_service.service.ClaimService;
import com.chubb.claims.claims_service.service.ClaimWorkflowService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ClaimPickUpConcurrencyTest {

    private static final int ROUNDS = 25;

    @Autowired ClaimService claimService;
    @Autowired ClaimWorkflowService workflow;
    @Autowired ClaimRepository claims;

    private UUID newClaim() {
        var request = new SubmitClaimRequest("SG", ClaimType.MOTOR, "POL-TEST",
                LocalDate.now(), "Concurrency test", new BigDecimal("500.00"), "SGD");
        return claimService.submit(request, "claimant-1").getId();
    }

    /** Deterministic: two copies of the same claim at the same version, so the second save must fail. */
    @Test
    void staleUpdateIsRejectedByOptimisticLocking() {
        UUID id = newClaim();

        Claim copyA = claims.findById(id).orElseThrow();   // no surrounding transaction, so these are detached copies
        Claim copyB = claims.findById(id).orElseThrow();
        assertEquals(copyA.getVersion(), copyB.getVersion());

        copyA.pickUp("officer-1");
        claims.save(copyA);                                // succeeds and bumps the version

        copyB.pickUp("officer-2");
        assertThrows(OptimisticLockingFailureException.class, () -> claims.save(copyB));

        Claim stored = claims.findById(id).orElseThrow();
        assertEquals("officer-1", stored.getAssignedOfficerId());
        assertEquals(ClaimStatus.UNDER_REVIEW, stored.getStatus());
    }

    /** Stress: two officers pick up the same claim at the same moment, repeatedly. */
    @Test
    void onlyOneOfTwoSimultaneousPickUpsWins() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        AtomicInteger optimisticConflicts = new AtomicInteger();
        AtomicInteger alreadyAssigned = new AtomicInteger();
        try {
            for (int round = 0; round < ROUNDS; round++) {
                UUID id = newClaim();
                CyclicBarrier start = new CyclicBarrier(2);
                Future<String> f1 = pool.submit(() -> attempt(id, "officer-1", start));
                Future<String> f2 = pool.submit(() -> attempt(id, "officer-2", start));
                String o1 = f1.get(30, TimeUnit.SECONDS);
                String o2 = f2.get(30, TimeUnit.SECONDS);
                List<String> outcomes = List.of(o1, o2);

                assertEquals(1, outcomes.stream().filter("WON"::equals).count(),
                        "round " + round + " should have exactly one winner: " + outcomes);

                for (String o : outcomes) {
                    if ("OPTIMISTIC_LOCK".equals(o)) optimisticConflicts.incrementAndGet();
                    if ("ALREADY_ASSIGNED".equals(o)) alreadyAssigned.incrementAndGet();
                }

                // the stored claim belongs to the winner, and the loser left no audit row behind
                String winner = "WON".equals(o1) ? "officer-1" : "officer-2";
                Claim stored = claimService.getVisibleTo(id, "any", false);
                assertEquals(winner, stored.getAssignedOfficerId(), "round " + round);
                assertEquals(ClaimStatus.UNDER_REVIEW, stored.getStatus(), "round " + round);
                assertEquals(2, claimService.history(id, "any", false).size(),
                        "round " + round + ": expected submitted + one pick-up entry only");
            }
        } finally {
            pool.shutdownNow();
        }
        System.out.printf("Pick-up race over %d rounds: %d lost on optimistic-lock conflict, %d lost on already-assigned%n",
                ROUNDS, optimisticConflicts.get(), alreadyAssigned.get());
    }

    private String attempt(UUID id, String officer, CyclicBarrier start) throws Exception {
        start.await(10, TimeUnit.SECONDS);                 // release both threads together
        try {
            workflow.pickUp(id, officer);
            return "WON";
        } catch (ClaimConflictException e) {
            return "ALREADY_ASSIGNED";
        } catch (OptimisticLockingFailureException e) {
            return "OPTIMISTIC_LOCK";
        }
    }
}