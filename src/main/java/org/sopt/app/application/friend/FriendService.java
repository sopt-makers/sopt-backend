package org.sopt.app.application.friend;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.jetbrains.annotations.NotNull;
import org.sopt.app.application.poke.PokeInfo.Relationship;
import org.sopt.app.application.user.UserWithdrawEvent;
import org.sopt.app.common.exception.NotFoundException;
import org.sopt.app.common.response.ErrorCode;
import org.sopt.app.common.utils.AnonymousNameGenerator;
import org.sopt.app.domain.entity.Friend;
import org.sopt.app.domain.enums.Friendship;
import org.sopt.app.interfaces.postgres.FriendRepository;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FriendService {

    private final Random random = new Random();
    private final FriendRepository friendRepository;
    private final AnonymousNameGenerator anonymousNameGenerator;

    @Transactional(readOnly = true)
    public List<Friend> findAllFriendsByFriendship(Long userId, Integer lowerLimit, Integer upperLimit) {
        HashMap<Long, Integer> map = getPokeCountMap(userId);

        return map.entrySet().stream()
                .filter(entry -> entry.getValue() >= lowerLimit && entry.getValue() < upperLimit)
                .sorted(Collections.reverseOrder(java.util.Map.Entry.comparingByValue()))
                .map(entry -> Friend.builder()
                        .userId(userId)
                        .friendUserId(entry.getKey())
                        .pokeCount(entry.getValue())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public int findAllFriendSizeByFriendship(Long userId, Integer lowerLimit, Integer upperLimit) {
        HashMap<Long, Integer> map = getPokeCountMap(userId);

        val count = map.entrySet().stream()
                .filter(entry -> entry.getValue() >= lowerLimit && entry.getValue() < upperLimit)
                .count();

        return (int) count;
    }

    @NotNull
    private HashMap<Long, Integer> getPokeCountMap(Long userId) {
        HashMap<Long, Integer> map = new HashMap<>();

        val friendsPokeMe = friendRepository.findAllByFriendUserId(userId);

        for (Friend friend : friendsPokeMe) {
            map.put(friend.getUserId(), friend.getPokeCount());
        }

        val friendsPokeByMe = friendRepository.findAllByUserId(userId);

        for (Friend friend : friendsPokeByMe) {
            if (map.containsKey(friend.getFriendUserId())) {
                map.put(friend.getFriendUserId(), map.get(friend.getFriendUserId()) + friend.getPokeCount());
            } else {
                map.put(friend.getFriendUserId(), friend.getPokeCount());
            }
        }
        return map;
    }

    @Transactional(readOnly = true)
    public Page<Friend> findAllFriendsByFriendship(
            Long userId, Integer lowerLimit, Integer upperLimit, Pageable pageable
    ) {
        val map = getPokeCountMap(userId);
        val friendIds = map.entrySet().stream()
                .filter(entry -> entry.getValue() >= lowerLimit && entry.getValue() < upperLimit)
                .sorted(Collections.reverseOrder(java.util.Map.Entry.comparingByValue()))
                .map(Entry::getKey)
                .toList();

        return friendRepository.findAllByUserIdAndFriendUserIdInOrderByPokeCount(userId, friendIds, pageable);
    }


    @Transactional
    public void registerFriendshipOf(Long userId, Long friendId) {
        if (friendRepository.existsByUserIdAndFriendUserId(userId, friendId)) {
            return;
        }
        Friend createdRelationUserToFriend = Friend.builder()
                .userId(userId)
                .friendUserId(friendId)
                .pokeCount(1)
                .anonymousName(anonymousNameGenerator.generate())
                .build();
        friendRepository.save(createdRelationUserToFriend);
    }

    @Transactional
    public void applyPokeCount(Long pokerId, Long pokedId) {
        Friend friendship = friendRepository.findByUserIdAndFriendUserId(pokerId, pokedId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.FRIENDSHIP_NOT_FOUND));
        friendship.addPokeCount();
    }

    @Transactional(readOnly = true)
    public boolean isFriendEachOther(Long pokerId, Long pokedId) {
        Optional<Friend> pokerToPokedRelation = friendRepository.findByUserIdAndFriendUserId(pokerId, pokedId);
        Optional<Friend> pokedToPokerRelation = friendRepository.findByUserIdAndFriendUserId(pokedId, pokerId);
        return pokerToPokedRelation.isPresent() && pokedToPokerRelation.isPresent();
    }

    @Transactional(readOnly = true)
    public Relationship getRelationInfo(Long pokerId, Long pokedId) {
        Optional<Friend> friendshipFromPokerToPoked = friendRepository.findByUserIdAndFriendUserId(pokerId, pokedId);
        Optional<Friend> friendshipFromPokedToPoker = friendRepository.findByUserIdAndFriendUserId(pokedId, pokerId);
        String anonymousName = "";
        int totalPokeNum = 0;
        if (friendshipFromPokerToPoked.isPresent()) {
            totalPokeNum += friendshipFromPokerToPoked.get().getPokeCount();
        }
        if (friendshipFromPokedToPoker.isPresent()) {
            totalPokeNum += friendshipFromPokedToPoker.get().getPokeCount();
            anonymousName = friendshipFromPokedToPoker.get().getAnonymousName();
        }
        return Relationship.builder()
                .pokeNum(totalPokeNum)
                .relationName(decideRelationName(totalPokeNum))
                .anonymousName(anonymousName)
                .build();
    }

    private String decideRelationName(Integer pokeCount) {
        if (pokeCount >= Friendship.SOULMATE.getLowerLimit()) {
            return Friendship.SOULMATE.getFriendshipName();
        }
        if (pokeCount >= Friendship.BEST_FRIEND.getLowerLimit()) {
            return Friendship.BEST_FRIEND.getFriendshipName();
        }
        if (pokeCount >= Friendship.NEW_FRIEND.getLowerLimit()) {
            return Friendship.NEW_FRIEND.getFriendshipName();
        }
        return Friendship.NON_FRIEND.getFriendshipName();
    }

    @Transactional(readOnly = true)
    public List<Long> getMutualFriendIds(Long pokerId, Long pokedId) {
        Set<Long> pokerFriendIds = friendRepository.findAllOfFriendIdsByUserId(pokerId);
        Set<Long> pokedFriendIds = friendRepository.findAllOfFriendIdsByUserId(pokedId);
        return pokerFriendIds.stream()
                .filter(pokedFriendIds::contains)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Long> getPokeFriendIdsInRandomOrder(Long userId) {
        val friendIdsPokeMe = friendRepository.findAllByFriendUserId(userId).stream()
                .map(Friend::getUserId)
                .toList();

        val friends = friendRepository.findAllByUserIdAndFriendUserIdIn(userId, friendIdsPokeMe);

        if (friendIdsPokeMe.isEmpty() || friends.isEmpty()) {
            throw new NotFoundException(ErrorCode.FRIENDSHIP_NOT_FOUND);
        }

        List<Long> friendIds = new ArrayList<>(friends.stream().map(Friend::getFriendUserId).toList());
        Collections.shuffle(friendIds, random);
        return friendIds;
    }

    @Transactional(readOnly = true)
    public boolean getIsNewUser(Long userId) {
        val friendUserPokeMe = friendRepository.findAllByFriendUserId(userId).stream()
                .map(Friend::getUserId)
                .toList();
        val friends = friendRepository.findAllByUserIdAndFriendUserIdIn(userId, friendUserPokeMe);
        return friends.isEmpty();
    }

    // 단순 단일 조회 — @Transactional 생략
    public Set<Long> findAllFriendIdsByUserId(Long userId) {
        return friendRepository.findAllOfFriendIdsByUserId(userId);
    }

    @Transactional(readOnly = true)
    public int sumPokeCountByFriendship(Long userId, Integer lowerLimit, Integer upperLimit) {
        HashMap<Long, Integer> map = getPokeCountMap(userId);

        return map.values().stream()
            .filter(count -> count >= lowerLimit && count < upperLimit)
            .mapToInt(Integer::intValue)
            .sum();
    }

    @Transactional
    @EventListener(UserWithdrawEvent.class)
    public void handleUserWithdrawEvent(final UserWithdrawEvent event) {
        friendRepository.deleteAllByFriendUserIdInQuery(event.getUserId());
        friendRepository.deleteAllByUserIdInQuery(event.getUserId());
    }
}
