import test from "node:test";
import assert from "node:assert/strict";
import { authRoute, consoles, isAuthPath } from "./authRoutes.js";

test("each console maps its direct link to the exact account role", () => {
  for (const item of consoles) {
    for (const suffix of ["", "/"]) {
      const path = `/signin/${item.slug}${suffix}`;
      assert.equal(authRoute(path).console.role, item.role);
      assert.equal(isAuthPath(path), true);
    }
  }
});

test("selector and unknown consoles cannot select a privileged role", () => {
  for (const path of ["/signin", "/signin/owner", "/services", "/"]) {
    assert.equal(authRoute(path).console, null);
  }
  assert.equal(authRoute("/signup").signup, true);
  assert.equal(isAuthPath("/services"), false);
});
