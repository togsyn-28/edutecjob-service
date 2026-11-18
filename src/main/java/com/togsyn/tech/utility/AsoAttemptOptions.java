package com.togsyn.tech.utility;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Private persisted presentation state for ASO attempts -- same role and
 * schema shape as GdAttemptOptions, just for ASO's question count instead of
 * GD's fixed 50. A dynamic ASO quiz is always scoped to exactly one paper
 * (150 questions) -- see AsoDynamicAssemblyService.assembleForNewAttempt()
 * (ai-service), which requires a single paperId -- so there is no single
 * fixed count to hardcode here the way GD's 50 is; the only real invariant
 * is internal self-consistency (the snapshot's own question set matches the
 * attempt's own persisted questions), checked below without assuming a
 * specific number. Kept as its own class rather than generalizing
 * GdAttemptOptions in place, since that class is already live in production
 * for GD and changing its hardcoded question-count invariant is a bigger,
 * riskier edit than duplicating 40 lines for a second exam. Option IDs
 * remain database identities, never display indices or answer labels. No
 * key is stored in this snapshot. */
public final class AsoAttemptOptions {
 private AsoAttemptOptions(){}
 private static final ObjectMapper JSON=new ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
     .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
 public record State(String language,Map<Long,List<Long>> orders){}
 private static void check(boolean b){if(!b)throw new IllegalStateException("ASO option-order snapshot is invalid");}
 private static String hash(String binding)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(binding.getBytes(StandardCharsets.UTF_8)));}
 public static String create(Map<Long,List<Long>> orders,String binding,String language){
  try {
   var node=JSON.createObjectNode().put("schemaVersion","ASO_ATTEMPT_OPTIONS_V1").put("bindingSha256",hash(binding)).put("displayLanguage",language);
   var rows=node.putObject("orders");for(var e:orders.entrySet()){var a=rows.putArray(e.getKey().toString());for(Long id:e.getValue())a.add(id);}
   String raw=node.toString();read(raw,orders,binding);return raw;
  }catch(Exception e){throw new IllegalStateException("Cannot persist ASO option order",e);}
 }
 public static State read(String raw,Map<Long,List<Long>> canonical,String binding){
  try {
   check(raw!=null&&!raw.isBlank()&&raw.length()<500000);JsonNode n=JSON.readTree(raw);
   check("ASO_ATTEMPT_OPTIONS_V1".equals(n.path("schemaVersion").asText())&&hash(binding).equals(n.path("bindingSha256").asText()));
   String language=n.path("displayLanguage").asText();check(Set.of("ENGLISH","TELUGU").contains(language));
   check(n.path("orders").isObject()&&n.path("orders").size()==canonical.size()&&!canonical.isEmpty());
   Map<Long,List<Long>> orders=new LinkedHashMap<>();
   for(var e:canonical.entrySet()) {
    check(e.getKey()!=null&&e.getValue().size()==4&&new HashSet<>(e.getValue()).size()==4&&e.getValue().stream().noneMatch(Objects::isNull));
    JsonNode a=n.path("orders").path(e.getKey().toString());check(a.isArray()&&a.size()==4);List<Long> ids=new ArrayList<>();
    for(JsonNode id:a){check(id.isIntegralNumber()&&id.canConvertToLong());ids.add(id.longValue());}
    check(new HashSet<>(ids).size()==4&&new HashSet<>(ids).equals(new HashSet<>(e.getValue())));orders.put(e.getKey(),List.copyOf(ids));
   }
   return new State(language,Collections.unmodifiableMap(orders));
  }catch(Exception e){throw new IllegalStateException("ASO option-order snapshot is invalid",e);}
 }
 public static String withLanguage(String raw,Map<Long,List<Long>> canonical,String binding,String language){
  State old=read(raw,canonical,binding);check(Set.of("ENGLISH","TELUGU").contains(language));return create(old.orders(),binding,language);
 }
}
