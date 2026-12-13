'use strict';
// Original Postman packages, browserified unchanged apart from this tiny namespace wrapper.
module.exports = {
  Runtime: require('postman-runtime'),
  Collection: require('postman-collection'),
  Sandbox: require('postman-sandbox'),
  versions: {
    runtime: require('postman-runtime/package.json').version,
    collection: require('postman-collection/package.json').version,
    sandbox: require('postman-sandbox/package.json').version
  }
};
