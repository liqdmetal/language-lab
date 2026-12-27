// Pass a Playwright locator for a user-selected region of an authorized page.
export async function snapshot(region) {
  const observed_ms = Date.now();
  const values = await region.evaluate(root => {
    const matches = root.querySelectorAll('a[href],button,[role="link"],[role="button"]');
    const items = [];
    for (const node of matches) {
      if (!node.checkVisibility({visibilityProperty: true, opacityProperty: true}) ||
          node.closest('[aria-hidden="true"],[inert]')) continue;
      const role = node.getAttribute("role") || (node.tagName === "A" ? "link" : "button");
      if (role === "link" || role === "button") items.push(role);
      if (items.length > 12) break;
    }
    return items;
  });
  if (!values.length || values.length > 12) throw Error("Select a region with 1 to 12 controls");
  return {domain: "browser", observed_ms, values};
}
