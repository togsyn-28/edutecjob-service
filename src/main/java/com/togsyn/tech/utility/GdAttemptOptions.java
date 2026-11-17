package com.togsyn.tech.utility;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Private persisted presentation state. Option IDs remain database identities,
 * never display indices or answer labels. No key is stored in this snapshot. */
public final class GdAttemptOptions {
 private GdAttemptOptions(){}
 private static final ObjectMapper JSON=new ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
     .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
 public record State(String language,Map<Long,List<Long>> orders){}
 private static void check(boolean b){if(!b)throw new IllegalStateException("GD option-order snapshot is invalid");}
 private static String hash(String binding)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(binding.getBytes(StandardCharsets.UTF_8)));}
 public static String create(Map<Long,List<Long>> orders,String binding,String language){
  try {
   var node=JSON.createObjectNode().put("schemaVersion","GD_ATTEMPT_OPTIONS_V1").put("bindingSha256",hash(binding)).put("displayLanguage",language);
   var rows=node.putObject("orders");for(var e:orders.entrySet()){var a=rows.putArray(e.getKey().toString());for(Long id:e.getValue())a.add(id);}
   String raw=node.toString();read(raw,orders,binding);return raw;
  }catch(Exception e){throw new IllegalStateException("Cannot persist GD option order",e);}
 }
 public static State read(String raw,Map<Long,List<Long>> canonical,String binding){
  try {
   check(raw!=null&&!raw.isBlank()&&raw.length()<100000);JsonNode n=JSON.readTree(raw);
   check("GD_ATTEMPT_OPTIONS_V1".equals(n.path("schemaVersion").asText())&&hash(binding).equals(n.path("bindingSha256").asText()));
   String language=n.path("displayLanguage").asText();check(Set.of("ENGLISH","TELUGU","HINDI").contains(language));
   check(n.path("orders").isObject()&&n.path("orders").size()==canonical.size()&&canonical.size()==50);
   Map<Long,List<Long>> orders=new LinkedHashMap<>();
   for(var e:canonical.entrySet()) {
    check(e.getKey()!=null&&e.getValue().size()==4&&new HashSet<>(e.getValue()).size()==4&&e.getValue().stream().noneMatch(Objects::isNull));
    JsonNode a=n.path("orders").path(e.getKey().toString());check(a.isArray()&&a.size()==4);List<Long> ids=new ArrayList<>();
    for(JsonNode id:a){check(id.isIntegralNumber()&&id.canConvertToLong());ids.add(id.longValue());}
    check(new HashSet<>(ids).size()==4&&new HashSet<>(ids).equals(new HashSet<>(e.getValue())));orders.put(e.getKey(),List.copyOf(ids));
   }
   return new State(language,Collections.unmodifiableMap(orders));
  }catch(Exception e){throw new IllegalStateException("GD option-order snapshot is invalid",e);}
 }
 public static String withLanguage(String raw,Map<Long,List<Long>> canonical,String binding,String language){
  State old=read(raw,canonical,binding);check(Set.of("ENGLISH","TELUGU","HINDI").contains(language));return create(old.orders(),binding,language);
 }
}
