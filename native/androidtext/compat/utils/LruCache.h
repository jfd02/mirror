// Based on system/core/libutils/include/utils/LruCache.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2012 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
#pragma once

#include <cstdint>
#include <list>
#include <unordered_map>
#include <utility>

namespace android {

using hash_t = uint32_t;

template <typename Key, typename Value>
struct OnEntryRemoved {
    virtual void operator()(Key&, Value&) = 0;
protected:
    ~OnEntryRemoved() = default;
};

template <typename Key, typename Value>
class LruCache {
    using Entries = std::list<std::pair<Key, Value>>;
    struct Hash {
        size_t operator()(const Key& key) const {
            if constexpr (requires { hash_type(key); }) return hash_type(key);
            // VariationSettings has equality but its hash lives in Font.cpp.
            // Those caches contain at most 32 entries.
            return 0;
        }
    };

public:
    explicit LruCache(size_t capacity) : capacity_(capacity) {}
    ~LruCache() { clear(); }

    LruCache(const LruCache&) = delete;
    LruCache& operator=(const LruCache&) = delete;

    const Value& get(const Key& key) {
        auto found = index_.find(key);
        if (found == index_.end()) return missing_;
        entries_.splice(entries_.begin(), entries_, found->second);
        return found->second->second;
    }

    void put(const Key& key, const Value& value) {
        auto found = index_.find(key);
        if (found != index_.end()) {
            // Android's LruCache keeps the first entry for a key.
            if (listener_) {
                Key discardedKey = key;
                Value discardedValue = value;
                (*listener_)(discardedKey, discardedValue);
            }
            return;
        }
        entries_.emplace_front(key, value);
        index_.emplace(entries_.front().first, entries_.begin());
        if (entries_.size() > capacity_) removeOldest();
    }

    void clear() {
        while (!entries_.empty()) removeOldest();
    }

    size_t size() const { return entries_.size(); }

    void setOnEntryRemovedListener(OnEntryRemoved<Key, Value>* listener) {
        listener_ = listener;
    }

private:
    void removeOldest() {
        auto& [key, value] = entries_.back();
        index_.erase(key);
        if (listener_) (*listener_)(key, value);
        entries_.pop_back();
    }

    size_t capacity_;
    Entries entries_;
    std::unordered_map<Key, typename Entries::iterator, Hash> index_;
    OnEntryRemoved<Key, Value>* listener_ = nullptr;
    const Value missing_{};
};

}  // namespace android
