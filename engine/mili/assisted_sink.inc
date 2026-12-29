// G2p receives the normalized sentence. Each Dict call is indexed by the
// source scalar position, including characters before/between raw spans.
class AssistedSink {
 public:
  AssistedSink(const Data& d, JoinSink& base, const std::string& text, size_t count)
      : d_(d), base_(base) {
    if (!current || !count || count>4096) return;
    try {
      slots_.resize(count);
      if (!current->read(current->user,reinterpret_cast<const unsigned char*>(text.data()),
                         text.size(),slots_.front().data(),count)) { slots_.clear(); return; }
      ++current->stats->calls;
    } catch (...) { slots_.clear(); }
  }
  void Dict(std::string_view original, size_t pos) {
    if (pos<slots_.size() && slots_[pos][0] && !slots_[pos][7]) {
      const std::string_view candidate(reinterpret_cast<const char*>(slots_[pos].data()));
      if (candidate==original || Known(candidate)) {
        ++current->stats->accepted;
        if (candidate!=original) ++current->stats->changed;
        base_.Dict(candidate);
        return;
      }
    }
    base_.Dict(original);
  }
  void Raw(size_t b,size_t e) { base_.Raw(b,e); }
 private:
  bool Known(std::string_view s) const {
    uint32_t lo=0,hi=d_.nsyl;
    while (lo<hi) {
      uint32_t mid=lo+(hi-lo)/2;
      auto item=d_.Syl(mid);
      if (item==s) return true;
      if (item<s) lo=mid+1; else hi=mid;
    }
    return false;
  }
  const Data& d_;
  JoinSink& base_;
  std::vector<std::array<unsigned char,8>> slots_;
};
