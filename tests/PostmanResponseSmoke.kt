package com.uuoxz.webinspector
fun main(){var n=0;fun test(name:String,ok:Boolean){check(ok){name};n++;println("PASS $name")}
 val data="""{"code":200,"millis":20,"body":"{\"ok\":true}","headers":{"content-type":"application/json"}}"""
 val fakeBridge:(String,List<String>)->String={op,args->check(op=="postman.sendRequest"&&args.size==1);"{\"code\":201,\"status\":\"Created\",\"responseTime\":4,\"headers\":[{\"key\":\"Content-Type\",\"value\":\"application/json\"}],\"body\":\"{\\\"nested\\\":true}\"}"}
 fun run(script:String,bridge:((String,List<String>)->String)?=null)=ScriptEngine.run(PostmanTestCore.program(script),data,bridge=bridge)
 test("status",run("pm.test('status',function(){pm.response.to.have.status(200);});").contains("PASS status"))
 test("failure",run("pm.test('status',function(){pm.response.to.have.status(404);});").contains("FAIL status"))
 test("JSON property",run("pm.test('json',function(){pm.expect(pm.response.json()).to.have.property('ok').equal(true);});").contains("PASS json"))
 test("time",run("pm.test('time',function(){pm.expect(pm.response.responseTime).to.be.below(100);});").contains("PASS time"))
 test("sendRequest callback",run("pm.test('network',function(){pm.sendRequest('https://example.com',function(err,res){pm.expect(err).to.equal(null);pm.expect(res.code).to.equal(201);pm.expect(res.json()).to.have.property('nested').equal(true);});});",fakeBridge).contains("PASS network"))
 test("sendRequest denied without bridge",run("pm.test('network',function(){pm.sendRequest('https://example.com');});").contains("FAIL network"))
 test("no Java",run("pm.test('Java',function(){java.lang.System.getProperty('user.home');});").contains("FAIL Java"))
 test("large script rejected",runCatching{PostmanTestCore.program("x".repeat(24001))}.isFailure)
 val req="""{"url":"https://example.com/{{id}}","method":"POST","headers":[{"key":"X-Old","value":"old"}],"body":"{{id}}"}"""
 fun prepare(script:String,bridge:((String,List<String>)->String)?=null)=ScriptEngine.run(PostmanTestCore.preRequestProgram(script),req,bridge=bridge)
 val updated=prepare("pm.variables.set('id','7');pm.request.headers.upsert({key:'X-Test',value:'{{id}}'});pm.request.headers.remove('x-old');")
 test("pre-request variable URL",updated.contains("https://example.com/7"))
 test("pre-request header",updated.contains("\"key\":\"X-Test\"")&&updated.contains("\"value\":\"7\"")&&!updated.contains("X-Old"))
 test("pre-request body",updated.contains("\"body\":\"7\""))
 test("pre-request unresolved variable preserved",prepare("pm.variables.set('other','x');").contains("{{id}}"))
 test("pre-request reserved header",runCatching{prepare("pm.request.headers.upsert({key:'Host',value:'x'});")}.isFailure)
 test("pre-request sendRequest",prepare("pm.sendRequest('https://example.com',function(err,res){if(err)throw err;pm.environment.set('nested',String(res.code));});",fakeBridge).contains("\"nested\":\"201\""))
 test("pre-request network denied",runCatching{prepare("pm.sendRequest('https://example.com');")}.isFailure)
 test("pre-request invalid name",runCatching{prepare("pm.variables.set('__ bad','x');")}.isFailure)
 println("$n/$n explicit Postman script tests")
}
