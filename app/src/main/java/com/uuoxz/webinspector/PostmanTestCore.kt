package com.uuoxz.webinspector

/** Postman-compatible bounded script bootstrap for the isolated Rhino process. */
internal object PostmanTestCore {
    fun program(source:String):String {require(source.length in 1..24_000){"Test script size limit"};return TEST_BOOTSTRAP+"\n"+source+"\n;print('Completed '+__count+' tests');print('__WI_STATE__'+JSON.stringify({environment:__env.toObject(),collection:__collection.toObject()}));"}
    fun preRequestProgram(source:String):String {require(source.length in 1..24_000){"Pre-request script size limit"};return PRE_REQUEST+"\n(function(){\n"+source+"\n})();\nJSON.stringify(__requestResult());"}
    private val COMMON="""
        function __key(k){k=String(k);if(!/^[A-Za-z0-9_.-]{1,100}${'$'}/.test(k))throw Error('Invalid variable name');return k;}
        function __value(v){v=String(v);if(v.length>4096)throw Error('Variable size limit');return v;}
        function __scope(initial){var data=Object.create(null);Object.keys(initial||{}).slice(0,2000).forEach(function(k){if(/^[A-Za-z0-9_.-]{1,100}${'$'}/.test(k))data[k]=String(initial[k]).slice(0,4096);});return {get:function(k){return data[__key(k)];},set:function(k,v){data[__key(k)]=__value(v);if(Object.keys(data).length>2000)throw Error('Variable count limit');},unset:function(k){delete data[__key(k)];},has:function(k){return Object.prototype.hasOwnProperty.call(data,__key(k));},toObject:function(){var o={};Object.keys(data).forEach(function(k){o[k]=data[k];});return o;}};}
        function __replaceWith(scopes,s){return String(s).replace(/\{\{([A-Za-z0-9_.-]+)\}\}/g,function(m,k){for(var i=0;i<scopes.length;i++){var v=scopes[i].get(k);if(v!==undefined)return v;}return m;});}
        function __hostResponse(raw){var d=JSON.parse(raw), hs=d.headers||[];var map={};hs.forEach(function(h){var k=String(h.key||'').toLowerCase();if(!map[k])map[k]=[];map[k].push(String(h.value||''));});return {code:Number(d.code||0),status:String(d.status||d.code||''),responseTime:Number(d.responseTime||0),text:function(){return String(d.body||'');},json:function(){return JSON.parse(String(d.body||''));},headers:{get:function(k){var a=map[String(k).toLowerCase()];return a&&a[0];},has:function(k){return !!map[String(k).toLowerCase()];},all:function(){return hs.slice();}}};}
        function __sendRequest(req,cb){if(typeof __wi!=='function')throw Error('pm.sendRequest host bridge unavailable');var spec=(typeof req==='string')?{url:req}:req;if(!spec||typeof spec!=='object')throw Error('Invalid pm.sendRequest request');try{var response=__hostResponse(__wi('postman.sendRequest',JSON.stringify(spec)));if(typeof cb==='function')cb(null,response);return {then:function(ok){return ok(response);},catch:function(){return this;}};}catch(e){if(typeof cb==='function'){cb(e,null);return {then:function(){return this;},catch:function(f){return f(e);}};}throw e;}}
    """.trimIndent()
    private val PRE_REQUEST=(COMMON+"\n"+"""
        var __req=JSON.parse(input), __headers=[];
        var __local=__scope({}), __env=__scope(__req.environment||{}), __collection=__scope(__req.collection||{}), __globals=__scope({});
        function __replace(s){return __replaceWith([__local,__env,__collection,__globals],s);}
        function __checked(h){var k=String(h.key||'');var v=String(h.value||'');if(!/^[!#%&'*+.^_`|~0-9A-Za-z-]+${'$'}/.test(k)||/[\r\n]/.test(v)||/^(host|content-length|transfer-encoding|connection|accept-encoding)${'$'}/i.test(k))throw Error('Invalid header');return {key:k,value:v};}
        function __add(h){__headers.push(__checked(h));}
        function __upsert(h){h=__checked(h);__headers=__headers.filter(function(x){return x.key.toLowerCase()!==h.key.toLowerCase();});__headers.push(h);}
        (__req.headers||[]).forEach(function(h){__add(h);});
        var pm={variables:__local,environment:__env,collectionVariables:__collection,globals:__globals,sendRequest:__sendRequest,request:{headers:{upsert:__upsert,add:__add,remove:function(k){k=String(k).toLowerCase();__headers=__headers.filter(function(x){return x.key.toLowerCase()!==k;});},get:function(k){k=String(k).toLowerCase();var x=__headers.find(function(v){return v.key.toLowerCase()===k;});return x&&x.value;},all:function(){return __headers.slice();}}}};
        pm.variables.replaceIn=pm.environment.replaceIn=pm.collectionVariables.replaceIn=pm.globals.replaceIn=__replace;
        function __requestResult(){var h=__headers.map(function(x){return {key:x.key,value:__replace(x.value)};});return {url:__replace(__req.url),method:String(__req.method||'GET').toUpperCase(),headers:h,body:__replace(__req.body||''),environment:__env.toObject(),collection:__collection.toObject()};}
    """.trimIndent())
    private val TEST_BOOTSTRAP=(COMMON+"\n"+"""
        var __data=JSON.parse(input), __count=0, __local=__scope({}), __env=__scope(__data.environment||{}), __collection=__scope(__data.collection||{}), __globals=__scope({});
        function __assert(ok,msg){if(!ok)throw new Error(msg);}
        function __equal(a,b){return JSON.stringify(a)===JSON.stringify(b);}
        function __expect(value){var chain={};chain.to=chain;chain.be=chain;chain.have=chain;chain.not={};
          chain.equal=function(x){__assert(value===x,'Expected strict equality');return chain;};
          chain.eql=function(x){__assert(__equal(value,x),'Expected deep equality');return chain;};
          chain.include=function(x){__assert(typeof value==='string'||Array.isArray(value),'Not a string or array');__assert(value.indexOf(x)!==-1,'Expected inclusion');return chain;};
          chain.below=function(x){__assert(typeof value==='number'&&value<x,'Expected below');return chain;};chain.above=function(x){__assert(typeof value==='number'&&value>x,'Expected above');return chain;};
          chain.property=function(k){__assert(value!=null&&Object.prototype.hasOwnProperty.call(value,k),'Missing property '+k);return __expect(value[k]);};
          chain.match=function(r){__assert(r&&typeof r.test==='function'&&r.test(String(value)),'Expected regex match');return chain;};
          chain.oneOf=function(a){__assert(Array.isArray(a)&&a.indexOf(value)!==-1,'Expected oneOf');return chain;};
          chain.not.equal=function(x){__assert(value!==x,'Expected inequality');return chain;};chain.not.eql=function(x){__assert(!__equal(value,x),'Expected deep inequality');return chain;};chain.not.include=function(x){__assert((typeof value==='string'||Array.isArray(value))&&value.indexOf(x)===-1,'Expected exclusion');return chain;};chain.ok=function(){__assert(!!value,'Expected truthy');return chain;};chain.true=function(){__assert(value===true,'Expected true');return chain;};chain.false=function(){__assert(value===false,'Expected false');return chain;};chain.null=function(){__assert(value===null,'Expected null');return chain;};chain.undefined=function(){__assert(value===undefined,'Expected undefined');return chain;};chain.lengthOf=function(n){__assert(value!=null&&value.length===n,'Unexpected length');return chain;};chain.least=function(n){__assert(typeof value==='number'&&value>=n,'Expected at least');return chain;};chain.most=function(n){__assert(typeof value==='number'&&value<=n,'Expected at most');return chain;};return chain;}
        var __headerMap={};Object.keys(__data.headers||{}).forEach(function(k){__headerMap[k.toLowerCase()]=String(__data.headers[k]);});
        var pm={variables:__local,environment:__env,collectionVariables:__collection,globals:__globals,sendRequest:__sendRequest,response:{code:__data.code,status:String(__data.code),responseTime:__data.millis,text:function(){return __data.body;},json:function(){return JSON.parse(__data.body);},headers:{get:function(k){return __headerMap[String(k).toLowerCase()];},has:function(k){return Object.prototype.hasOwnProperty.call(__headerMap,String(k).toLowerCase());}},to:{have:{status:function(n){__assert(__data.code===n,'Unexpected HTTP status');}}}},expect:__expect,test:function(name,fn){if(++__count>100)throw new Error('Test count limit');try{fn();print('PASS '+String(name).slice(0,120));}catch(e){print('FAIL '+String(name).slice(0,120)+': '+String(e).slice(0,200));}}};
        pm.variables.replaceIn=pm.environment.replaceIn=pm.collectionVariables.replaceIn=pm.globals.replaceIn=function(s){return __replaceWith([__local,__env,__collection,__globals],s);};
        var tests={};
    """.trimIndent())
}
