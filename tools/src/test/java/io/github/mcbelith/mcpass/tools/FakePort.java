package io.github.mcbelith.mcpass.tools;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** An in-memory PassToolPort for the tool tests. */
final class FakePort implements PassToolPort {

    final Set<UUID> online = new HashSet<>();
    final List<MCPass> passes = new ArrayList<>();
    final List<MCPassDefinition> definitions = new ArrayList<>();
    String noAccount;
    final List<Account> asked = new ArrayList<>();

    record Pass(Account account, String id, boolean active, int points, Instant end) implements MCPass {
        @Override public long getId() { return 1L; }
        @Override public Account getAccount() { return account; }
        @Override public String getMcpassId() { return id; }
        @Override public boolean isActive() { return active; }
        @Override public int getPoints() { return points; }
        @Override public Instant getTimeEnd() { return end; }
    }

    record Definition(String id) implements MCPassDefinition {
        @Override public String getId() { return id; }
        @Override public String getHeadTexture() { return ""; }
    }

    @Override
    public CompletableFuture<Boolean> isOnlinePlayer(UUID playerUuid) {
        return CompletableFuture.completedFuture(online.contains(playerUuid));
    }

    @Override
    public CompletableFuture<AccountAnswer> playerAccount(UUID playerUuid) {
        return CompletableFuture.completedFuture(noAccount != null
            ? new AccountAnswer(null, noAccount)
            : new AccountAnswer(Account.player(playerUuid), null));
    }

    @Override
    public CompletableFuture<Collection<MCPass>> passes(Account account) {
        asked.add(account);
        return CompletableFuture.completedFuture(passes.stream().filter(p -> p.getAccount().equals(account)).toList());
    }

    @Override
    public CompletableFuture<Optional<MCPass>> activePass(Account account) {
        asked.add(account);
        return CompletableFuture.completedFuture(
            passes.stream().filter(p -> p.getAccount().equals(account) && p.isActive()).findFirst());
    }

    @Override
    public CompletableFuture<Collection<MCPassDefinition>> definitions() {
        return CompletableFuture.completedFuture(definitions);
    }
}
