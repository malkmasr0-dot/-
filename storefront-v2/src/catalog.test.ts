import { describe, expect, it } from "vitest";
import { categories, categoryGroups } from "./catalog";

describe("approved storefront catalog", () => {
  it("does not include adult men's categories", () => {
    expect(categories.some((item) => /رجالي|رجال/.test(item))).toBe(false);
  });
  it("includes boys' clothing under children's categories", () => {
    expect(categoryGroups.children).toContain("ملابس ولادي");
  });
  it("includes home and women's shopping categories", () => {
    expect(categoryGroups.women).toContain("أحذية حريمي");
    expect(categoryGroups.home).toContain("مستلزمات البيت والديكور");
  });
});
