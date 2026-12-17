// SonarQube injects styles after navigation. Restore scrolling after they settle.
function restoreScrolling() {
  document.body.style.overflowY = "auto";
  for (const element of document.body.querySelectorAll("*")) {
    const style = getComputedStyle(element);
    if (style.overflowY === "hidden" && ["auto", "scroll"].includes(style.overflowX)) {
      element.style.overflowY = "auto";
    }
  }
}

let pending;
const observer = new MutationObserver(records => {
  for (const record of records) {
    if (Array.from(record.addedNodes).some(node => node.nodeName === "STYLE" || node.nodeName === "LINK")) {
      clearTimeout(pending);
      pending = setTimeout(restoreScrolling, 100);
      return;
    }
  }
});
observer.observe(document.head, { childList: true });
for (const delay of [300, 800, 2000]) {
  setTimeout(restoreScrolling, delay);
}
