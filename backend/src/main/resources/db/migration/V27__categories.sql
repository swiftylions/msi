-- Course categories, editable by the owner. A group holds categories; a course is tagged with category
-- names (education.course_topic.name), so renaming a category renames those tags in the same transaction.
CREATE TABLE education.category_group (
    id       UUID         PRIMARY KEY,
    name     VARCHAR(100) NOT NULL UNIQUE,
    position INT          NOT NULL
);
CREATE TABLE education.category (
    id       UUID        PRIMARY KEY,
    group_id UUID        NOT NULL REFERENCES education.category_group (id),
    name     VARCHAR(60) NOT NULL UNIQUE,
    position INT         NOT NULL
);
CREATE INDEX category_group_idx ON education.category (group_id, position);

-- The list that used to live in categories.txt (MSI handover v7.1, section 4).

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'موسیقی و مبانی نظری', 0);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-7b88-9405-e62d175657d4', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'تئوری موسیقی', 0),
    ('01a2ab5a-c7ae-79e5-84be-00c2ae452b4a', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'سلفژ', 1),
    ('01a2ab5a-c7ae-7acf-9856-814eec5c58cc', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'نت‌خوانی', 2),
    ('01a2ab5a-c7ae-7dad-a179-eabfc66d341f', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'ریتم و وزن موسیقی', 3),
    ('01a2ab5a-c7ae-72b3-871f-fc95fabc4644', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'هارمونی', 4),
    ('01a2ab5a-c7ae-77f2-86a7-458379ceb521', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'هارمونی کلاسیک', 5),
    ('01a2ab5a-c7ae-70ab-a0c6-919e120b36cc', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'هارمونی جز', 6),
    ('01a2ab5a-c7ae-7b34-851f-24c2e739c0a8', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'کنترپوان', 7),
    ('01a2ab5a-c7ae-7a08-a451-b6943920e4c6', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'ارکستراسیون', 8),
    ('01a2ab5a-c7ae-7165-824c-8607973af48a', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'فرم‌شناسی موسیقی', 9),
    ('01a2ab5a-c7ae-71df-b844-7412899ec884', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'آنالیز موسیقی', 10),
    ('01a2ab5a-c7ae-7b53-b42f-7dcc8d6d0d97', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'تاریخ موسیقی', 11),
    ('01a2ab5a-c7ae-7733-b150-b3da505ba6d2', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'موسیقی‌شناسی', 12),
    ('01a2ab5a-c7ae-700c-bfc9-6cb7daf0e899', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'مبانی آهنگسازی', 13),
    ('01a2ab5a-c7ae-71f1-9f8f-13c1d02adc6f', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'آهنگسازی پیشرفته', 14),
    ('01a2ab5a-c7ae-7773-a531-830d1bc23a45', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'تنظیم موسیقی', 15),
    ('01a2ab5a-c7ae-77b5-8c99-6bf009d9e830', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'موسیقی فیلم', 16),
    ('01a2ab5a-c7ae-751a-b1d2-293c4889163b', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'موسیقی تئاتر', 17),
    ('01a2ab5a-c7ae-7dac-854a-76f4bb47f192', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'موسیقی بازی‌های ویدئویی', 18),
    ('01a2ab5a-c7ae-7314-9d6f-7af1e59d850b', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'آهنگسازی الکترونیک', 19),
    ('01a2ab5a-c7ae-726f-893c-ccc1f6b427d9', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'موسیقی تجربی', 20),
    ('01a2ab5a-c7ae-70e5-8cdd-a12a2022468b', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'مبانی موسیقی ایرانی', 21),
    ('01a2ab5a-c7ae-72b0-a561-bb19be2fae39', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'دستگاه‌ها و آوازهای موسیقی ایرانی', 22),
    ('01a2ab5a-c7ae-7daa-9861-e288c372c115', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'ردیف موسیقی ایرانی', 23),
    ('01a2ab5a-c7ae-74bd-adea-67f4d9ceadf5', '01a2ab5a-c7ae-7183-bdbd-cf22ae462e38', 'موسیقی نواحی ایران', 24);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'نوازندگی و تکنیک‌های سازها', 1);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-723a-ab36-e586fddb0363', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'پیانو', 0),
    ('01a2ab5a-c7ae-79e9-9af7-f821c3c97dbe', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'گیتار کلاسیک', 1),
    ('01a2ab5a-c7ae-70b8-8367-a467d5a19c48', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'گیتار پاپ', 2),
    ('01a2ab5a-c7ae-73b8-aba2-91dc687f444a', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'گیتار الکتریک', 3),
    ('01a2ab5a-c7ae-7d61-af42-125f7c61fdbf', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'گیتار آکوستیک', 4),
    ('01a2ab5a-c7ae-7122-af69-1e3b09f6614f', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'گیتار فلامنکو', 5),
    ('01a2ab5a-c7ae-72b0-b58c-f2d5b47def25', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'بیس گیتار', 6),
    ('01a2ab5a-c7ae-7e1e-b4da-9c0128234fe9', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'ویولن', 7),
    ('01a2ab5a-c7ae-7aa6-8f64-c674f0add2f0', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'ویولا', 8),
    ('01a2ab5a-c7ae-72c7-9e59-504756186880', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'ویولنسل', 9),
    ('01a2ab5a-c7ae-75cd-8104-42f7f4f5529b', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'کنترباس', 10),
    ('01a2ab5a-c7ae-70d2-9b5f-c63cc764d854', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'درامز', 11),
    ('01a2ab5a-c7ae-7605-94fe-c6d3c5d9c2dd', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'پرکاشن', 12),
    ('01a2ab5a-c7ae-7897-afa5-3e331eb10af6', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'تمبک', 13),
    ('01a2ab5a-c7ae-770a-9109-e910846f6df8', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'سنتور', 14),
    ('01a2ab5a-c7ae-79dd-ba1a-12b90a74e025', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'تار', 15),
    ('01a2ab5a-c7ae-7127-9a6e-6551007c937e', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'سه‌تار', 16),
    ('01a2ab5a-c7ae-7a6a-88c4-c87afbcead89', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'کمانچه', 17),
    ('01a2ab5a-c7ae-7b64-9823-754f2fb60d85', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'نی', 18),
    ('01a2ab5a-c7ae-720c-96b7-0a1620281499', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'عود', 19),
    ('01a2ab5a-c7ae-77ee-8209-a1080140dfef', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'قانون', 20),
    ('01a2ab5a-c7ae-7e01-9d85-1c1bd18fd33b', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'دف', 21),
    ('01a2ab5a-c7ae-7b63-a6ba-15599a54c4ee', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'سازهای بادی', 22),
    ('01a2ab5a-c7ae-761e-ae28-52b988f4198f', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'سازهای کوبه‌ای', 23),
    ('01a2ab5a-c7ae-7ab3-96ce-5acdefd74b8d', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'سازهای الکترونیک', 24),
    ('01a2ab5a-c7ae-7a8f-a937-1251fdf1b577', '01a2ab5a-c7ae-7fe6-985c-b1330eddb227', 'کیبورد و ورک‌استیشن', 25);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'وکال، خوانندگی و تکنیک‌های صدا', 2);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-7dff-b1d4-a0116c269237', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'مبانی خوانندگی', 0),
    ('01a2ab5a-c7ae-72d2-a389-ecf19d96d56a', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'تکنیک‌های تنفس', 1),
    ('01a2ab5a-c7ae-7cfd-9e2f-2083a233212e', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'صداسازی', 2),
    ('01a2ab5a-c7ae-78eb-a013-7d69557b7f53', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'تمرین‌های صوتی', 3),
    ('01a2ab5a-c7ae-7008-a3e3-671a1f8ded48', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'Mixed Voice', 4),
    ('01a2ab5a-c7ae-7848-904f-e0e6b69b7e1b', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'Chest Voice', 5),
    ('01a2ab5a-c7ae-793a-9547-0088ec7f681a', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'Head Voice', 6),
    ('01a2ab5a-c7ae-7cdc-8b4a-909467083841', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'Vocal Placement', 7),
    ('01a2ab5a-c7ae-7790-9355-dcc467886ebc', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'Throat Voicing', 8),
    ('01a2ab5a-c7ae-719b-962e-6ba2a8a0ebb1', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'Scream Vocal', 9),
    ('01a2ab5a-c7ae-7bc9-9b77-e2a4f5bc0ff4', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'Growl', 10),
    ('01a2ab5a-c7ae-74f0-b25d-6617c94c5b6f', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'تکنیک‌های وکال متال', 11),
    ('01a2ab5a-c7ae-7311-930a-c31c60a956a5', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'تکنیک‌های خوانندگی کلاسیک', 12),
    ('01a2ab5a-c7ae-7640-9d7d-96feecf420cd', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'تکنیک‌های خوانندگی پاپ', 13),
    ('01a2ab5a-c7ae-7c14-95a8-91a1e249e3a3', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'تکنیک‌های خوانندگی جز', 14),
    ('01a2ab5a-c7ae-799b-a6bb-62da69b3f994', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'تحریر', 15),
    ('01a2ab5a-c7ae-7b76-973a-385a9ac70da7', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'تکنیک‌های آواز ایرانی', 16),
    ('01a2ab5a-c7ae-7ce5-b553-9671ee387d9c', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'Vocal Tone Design', 17),
    ('01a2ab5a-c7ae-7110-bbac-b08a692afb71', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'پردازش و طراحی صدای وکال', 18),
    ('01a2ab5a-c7ae-7461-8fd2-506284930729', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'اجرای زنده', 19),
    ('01a2ab5a-c7ae-7b7d-b018-a053c3560b06', '01a2ab5a-c7ae-7ea0-9082-d309208fb833', 'آماده‌سازی صدا برای ضبط', 20);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'آهنگسازی، تنظیم و تولید موسیقی', 3);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-7d8d-a31e-37be0438837a', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'آهنگسازی', 0),
    ('01a2ab5a-c7ae-73f4-9e96-5e55192f1de0', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'تنظیم', 1),
    ('01a2ab5a-c7ae-70a2-b6c4-5fa02053b605', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'ملودی‌نویسی', 2),
    ('01a2ab5a-c7ae-70a1-95bc-99c9f7170b90', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'هارمونی کاربردی', 3),
    ('01a2ab5a-c7ae-7e84-8840-7e7149963ce2', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'ساخت آکورد', 4),
    ('01a2ab5a-c7ae-7558-a7dc-9c2b2e3f1da1', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'Voice Leading', 5),
    ('01a2ab5a-c7ae-701c-9097-bcb3d8c1abf9', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'Chord Progression', 6),
    ('01a2ab5a-c7ae-7429-978e-f74124f5a533', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'Groove Design', 7),
    ('01a2ab5a-c7ae-7b97-8f52-07b7a3cf887e', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'ریتم‌سازی', 8),
    ('01a2ab5a-c7ae-7346-8bd6-7b8ae7fcba03', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'ساخت بیت', 9),
    ('01a2ab5a-c7ae-790f-9a0c-e2723e6da019', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'موسیقی الکترونیک', 10),
    ('01a2ab5a-c7ae-71a4-9406-824824185d17', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'موسیقی ارکسترال', 11),
    ('01a2ab5a-c7ae-7e9a-935d-0dd80a6049db', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'موسیقی سینمایی', 12),
    ('01a2ab5a-c7ae-72c3-a6d6-1f7f3ecf1eec', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'موسیقی بازی', 13),
    ('01a2ab5a-c7ae-72f3-95d1-4b33f55a29ce', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'موسیقی پاپ', 14),
    ('01a2ab5a-c7ae-7b7f-a61c-4d8206e60ecf', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'راک', 15),
    ('01a2ab5a-c7ae-76b0-a28a-76a2261d48fd', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'متال', 16),
    ('01a2ab5a-c7ae-7c41-88b0-581e9d69d040', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'جز', 17),
    ('01a2ab5a-c7ae-74ea-a691-0888bde9c41d', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'ترنس', 18),
    ('01a2ab5a-c7ae-78c6-9109-f2bfde1e4692', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'هاوس', 19),
    ('01a2ab5a-c7ae-772d-8a42-e48f8de4db08', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'تکنو', 20),
    ('01a2ab5a-c7ae-7745-b6bf-7e9833da37a4', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'داب‌استپ', 21),
    ('01a2ab5a-c7ae-7f3c-b15e-9f42d3600bd5', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'Melodic Bass', 22),
    ('01a2ab5a-c7ae-7eb1-8fa3-fdd618b6a28a', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'Uplifting Trance', 23),
    ('01a2ab5a-c7ae-7d25-8d40-2944eb754a2d', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'سبک‌های مختلف موسیقی الکترونیک', 24),
    ('01a2ab5a-c7ae-7d9f-b350-94e39547f489', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'Music Production', 25),
    ('01a2ab5a-c7ae-7d31-bd6d-478eaae6a892', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'تنظیم حرفه‌ای', 26),
    ('01a2ab5a-c7ae-78f0-84a6-2144926ba99b', '01a2ab5a-c7ae-7a03-b0de-5eb1d70fdfba', 'ساختاردهی و تکمیل پروژه موسیقی', 27);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'نرم‌افزارها و ابزارهای تولید موسیقی', 4);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-7631-a5d7-90044924748f', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'Ableton Live', 0),
    ('01a2ab5a-c7ae-76ed-bcfc-5ec2dbd9a514', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'Cubase', 1),
    ('01a2ab5a-c7ae-74e5-ad92-c9da61636c11', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'FL Studio', 2),
    ('01a2ab5a-c7ae-7005-8e7b-4c6f2743e808', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'Logic Pro', 3),
    ('01a2ab5a-c7ae-76c9-8cf7-8976291c72bd', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'Pro Tools', 4),
    ('01a2ab5a-c7ae-7946-b3db-e6049336810f', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'Reaper', 5),
    ('01a2ab5a-c7ae-7883-be69-52afa439f594', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'Studio One', 6),
    ('01a2ab5a-c7ae-772d-a9c9-64b78f2603ba', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'نرم‌افزارهای نت‌نویسی', 7),
    ('01a2ab5a-c7ae-7ec1-acf2-4ddb1a558508', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'نرم‌افزارهای آهنگسازی', 8),
    ('01a2ab5a-c7ae-78ed-9e16-23649f654a21', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'نرم‌افزارهای سینتی‌سایزر', 9),
    ('01a2ab5a-c7ae-7beb-b60b-8eaef967c359', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'ابزارهای MIDI', 10),
    ('01a2ab5a-c7ae-76fb-b3ae-cf88e109576c', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'پلاگین‌های صوتی', 11),
    ('01a2ab5a-c7ae-705c-a4e5-09d1bd0eb1b6', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'ابزارهای پردازش سیگنال', 12),
    ('01a2ab5a-c7ae-7c91-9fc4-0718655d6823', '01a2ab5a-c7ae-7f4e-b4fe-d77959c695fc', 'ابزارهای طراحی صدا', 13);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'طراحی صدا و سنتز', 5);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-7a4d-8276-aedc4271f033', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'Sound Design', 0),
    ('01a2ab5a-c7ae-7101-958f-24662deb43d1', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'Sound Synthesis', 1),
    ('01a2ab5a-c7ae-7b6f-accf-24b5650c0ab5', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'Subtractive Synthesis', 2),
    ('01a2ab5a-c7ae-7acb-93aa-168d35288f84', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'FM Synthesis', 3),
    ('01a2ab5a-c7ae-7931-ad99-835d4dd0c5b6', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'Wavetable Synthesis', 4),
    ('01a2ab5a-c7ae-7189-9c1d-6ee0d3e83555', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'Granular Synthesis', 5),
    ('01a2ab5a-c7ae-7378-b085-89e50951195d', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'Physical Modeling', 6),
    ('01a2ab5a-c7ae-7201-ab09-3895fd5be611', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'Modular Synthesis', 7),
    ('01a2ab5a-c7ae-7434-8f7f-e1a9376b52a6', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'طراحی صدا با Serum', 8),
    ('01a2ab5a-c7ae-7839-84da-11ca81dcc305', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'طراحی صدا با سینتی‌سایزرهای سخت‌افزاری', 9),
    ('01a2ab5a-c7ae-7fbe-abc8-bdbbae178d11', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'طراحی صدای سینمایی', 10),
    ('01a2ab5a-c7ae-7dd4-ae89-8e61415ec147', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'طراحی صدای بازی', 11),
    ('01a2ab5a-c7ae-7887-98f3-66e1bcdd0691', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'طراحی افکت', 12),
    ('01a2ab5a-c7ae-7ef4-b595-d0c7658e4277', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'Foley', 13),
    ('01a2ab5a-c7ae-760b-a53c-9f86f53152a8', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'طراحی صدای محیط', 14),
    ('01a2ab5a-c7ae-70f7-ad0a-b6e6d909532a', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'طراحی صدای سازها', 15),
    ('01a2ab5a-c7ae-73f6-8cfe-f8c671a88819', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'Guitar Tone Design', 16),
    ('01a2ab5a-c7ae-7238-9e20-c3ed201596c1', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'Drum Sound Design', 17),
    ('01a2ab5a-c7ae-7d29-8335-917b6d12ffe3', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'ساخت Kick', 18),
    ('01a2ab5a-c7ae-7880-aec3-39f94c27484c', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'ساخت Bass', 19),
    ('01a2ab5a-c7ae-7584-80fa-75111e612b82', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'طراحی پد و لید', 20),
    ('01a2ab5a-c7ae-7079-9d0d-68ab0def9b57', '01a2ab5a-c7ae-7a52-b976-3ec47e619555', 'طراحی صدا برای سبک‌های مختلف موسیقی', 21);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'مهندسی صدا و فناوری صدا', 6);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-7df0-bc0e-c109f3614c5a', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'مبانی مهندسی صدا', 0),
    ('01a2ab5a-c7ae-7dd6-8847-73ff19d20dda', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'فیزیک صوت', 1),
    ('01a2ab5a-c7ae-7d6e-b34b-46cbc736c0e4', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'آکوستیک', 2),
    ('01a2ab5a-c7ae-7050-bd5d-dcd0036cb456', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'آکوستیک معماری', 3),
    ('01a2ab5a-c7ae-7bb7-aab2-3e8ad0e6d054', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'آکوستیک استودیو', 4),
    ('01a2ab5a-c7ae-72e0-98e9-35f32ee13b75', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'آکوستیک سینما', 5),
    ('01a2ab5a-c7ae-7564-a829-5c79a4627b1d', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'آکوستیک سالن', 6),
    ('01a2ab5a-c7ae-74cd-938a-3f7917c781c5', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'روان‌آکوستیک', 7),
    ('01a2ab5a-c7ae-7b6c-b410-663d9f78b101', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'الکترونیک صوتی', 8),
    ('01a2ab5a-c7ae-724a-9922-ba0f36281ddc', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'تجهیزات صوتی', 9),
    ('01a2ab5a-c7ae-76f8-a7ef-f86da18f9107', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'میکروفون‌شناسی', 10),
    ('01a2ab5a-c7ae-7028-bc6c-08130356d05e', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'بلندگوها', 11),
    ('01a2ab5a-c7ae-7870-96d3-cdc9a6dafbaf', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'آمپلی‌فایرها', 12),
    ('01a2ab5a-c7ae-71af-abe3-6fa03a797c9f', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'پردازش سیگنال دیجیتال', 13),
    ('01a2ab5a-c7ae-7b3d-8e9a-cb61d2f8588e', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'پردازش سیگنال آنالوگ', 14),
    ('01a2ab5a-c7ae-7ebf-b798-4940510f2d56', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'سیستم‌های صوتی', 15),
    ('01a2ab5a-c7ae-762b-81ce-d6ff94d093a7', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'طراحی و کالیبراسیون سیستم‌های صوتی', 16),
    ('01a2ab5a-c7ae-7704-9b33-707cfdd5be4a', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'اندازه‌گیری صوت', 17),
    ('01a2ab5a-c7ae-7376-a808-ba1e696e2475', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'تحلیل فرکانسی', 18),
    ('01a2ab5a-c7ae-7a4f-a8a4-8f7adc112314', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'اصول انتقال و انتشار صوت', 19),
    ('01a2ab5a-c7ae-7478-baf6-00881c87cd3f', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'طراحی و ساخت استودیو', 20),
    ('01a2ab5a-c7ae-7793-ad41-556769c30b25', '01a2ab5a-c7ae-7a85-87aa-e698f06c8f39', 'عیب‌یابی تجهیزات صوتی', 21);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'صدابرداری و ضبط', 7);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-7295-aa8a-7971feb68fef', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'صدابرداری استودیویی', 0),
    ('01a2ab5a-c7ae-764a-ae78-9477b67ff903', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'صدابرداری زنده', 1),
    ('01a2ab5a-c7ae-76ac-845f-e473cbe4c1d6', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'ضبط وکال', 2),
    ('01a2ab5a-c7ae-7b84-a33f-b334b2a77373', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'ضبط سازهای آکوستیک', 3),
    ('01a2ab5a-c7ae-7366-b9bf-b74a3c342d61', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'ضبط درامز', 4),
    ('01a2ab5a-c7ae-70b9-979e-d51d8d63da65', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'میکروفون‌گذاری', 5),
    ('01a2ab5a-c7ae-736e-9cc7-075a189e52aa', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'انتخاب میکروفون', 6),
    ('01a2ab5a-c7ae-716e-a37b-35f71700c6f5', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'تکنیک‌های Stereo Recording', 7),
    ('01a2ab5a-c7ae-7d01-8951-f645c7b8b3e4', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'ضبط آنالوگ', 8),
    ('01a2ab5a-c7ae-7bd0-ae22-0256186fd634', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'ضبط دیجیتال', 9),
    ('01a2ab5a-c7ae-703f-a29f-9aaf66c24d70', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'ضبط با تجهیزات سخت‌افزاری', 10),
    ('01a2ab5a-c7ae-70b9-9335-f6852583c97a', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'ضبط موسیقی ارکسترال', 11),
    ('01a2ab5a-c7ae-741d-8031-b7139c4d81da', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'صدابرداری کنسرت', 12),
    ('01a2ab5a-c7ae-78e4-89b5-0f318fd60b37', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'صدابرداری تئاتر', 13),
    ('01a2ab5a-c7ae-7a9e-bfcd-ac970c7e3e75', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'صدابرداری سینما', 14),
    ('01a2ab5a-c7ae-7c7a-8619-009f598bb622', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'صدابرداری محیطی', 15),
    ('01a2ab5a-c7ae-707c-9c30-26bf834ecce8', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'ضبط صدا برای بازی', 16),
    ('01a2ab5a-c7ae-7e32-aae3-6ede6dc48edc', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'ضبط و تولید پادکست', 17),
    ('01a2ab5a-c7ae-77be-b3d7-a5ea8870be10', '01a2ab5a-c7ae-7e81-8cde-fae7672dcbe2', 'طراحی زنجیره ضبط', 18);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'میکس، مسترینگ و پردازش صوت', 8);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-7c2b-9b47-dcddf831fa2b', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'مبانی میکس', 0),
    ('01a2ab5a-c7ae-76bf-9229-91b72cd32da5', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'میکس پیشرفته', 1),
    ('01a2ab5a-c7ae-7539-a71c-588bf0058222', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'مسترینگ', 2),
    ('01a2ab5a-c7ae-7cc4-bf4f-a4bec3657e3f', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'میکس موسیقی پاپ', 3),
    ('01a2ab5a-c7ae-71c4-bf16-98de9d03ed89', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'میکس راک و متال', 4),
    ('01a2ab5a-c7ae-79d3-adee-9d9460baae91', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'میکس موسیقی الکترونیک', 5),
    ('01a2ab5a-c7ae-70e9-b625-9aac5c4bb607', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'میکس موسیقی ارکسترال', 6),
    ('01a2ab5a-c7ae-784b-b63c-4ce36b3a2942', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Vocal Mixing', 7),
    ('01a2ab5a-c7ae-7b37-a18d-e02232acc3a4', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Drum Mixing', 8),
    ('01a2ab5a-c7ae-708c-aa6d-f94fd694d7a1', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Bass Mixing', 9),
    ('01a2ab5a-c7ae-7ca9-8f88-7015260e20e0', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'EQ', 10),
    ('01a2ab5a-c7ae-7903-993f-91a94ad87980', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Compression', 11),
    ('01a2ab5a-c7ae-7c96-8ff2-6922011ac1a0', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Saturation', 12),
    ('01a2ab5a-c7ae-7a12-b079-a802ba6d56ab', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Distortion', 13),
    ('01a2ab5a-c7ae-7114-9c41-a7db2dc86369', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Reverb', 14),
    ('01a2ab5a-c7ae-7f70-ab56-f4528a2fe285', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Delay', 15),
    ('01a2ab5a-c7ae-77bf-9bf6-1696d03d1504', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Limiting', 16),
    ('01a2ab5a-c7ae-7da5-a5dc-d1b9a9b30f17', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Clipping', 17),
    ('01a2ab5a-c7ae-760a-8cbb-13983483cec6', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Stereo Imaging', 18),
    ('01a2ab5a-c7ae-7652-9bd1-986e183d9e51', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Dynamic Processing', 19),
    ('01a2ab5a-c7ae-735b-8a0f-fdb02d74fe22', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Loudness', 20),
    ('01a2ab5a-c7ae-7b0a-8439-da5123afb582', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Phase', 21),
    ('01a2ab5a-c7ae-7739-92f2-9ff9de8e833f', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'پردازش موازی', 22),
    ('01a2ab5a-c7ae-72aa-a3dd-dc661b2b9a70', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'پردازش آنالوگ', 23),
    ('01a2ab5a-c7ae-747f-981f-be97fe6b8bed', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'پردازش دیجیتال', 24),
    ('01a2ab5a-c7ae-7da0-a02f-a810c7f85879', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'Mastering for Streaming', 25),
    ('01a2ab5a-c7ae-7baa-a435-15731b33b3e7', '01a2ab5a-c7ae-7202-b0cd-54d3155814c3', 'آماده‌سازی خروجی نهایی', 26);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'تدوین و ترمیم صوت', 9);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-72b7-92eb-b32cef754ae5', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'Audio Editing', 0),
    ('01a2ab5a-c7ae-7177-9f99-c106cfb75087', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'Dialogue Editing', 1),
    ('01a2ab5a-c7ae-7d88-8e5f-5d59936d6f21', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'Noise Reduction', 2),
    ('01a2ab5a-c7ae-7d36-b82c-9386361f720a', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'Restoration', 3),
    ('01a2ab5a-c7ae-732b-a214-69888c8d3bfa', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'حذف نویز', 4),
    ('01a2ab5a-c7ae-788f-a6ce-337fb9d02883', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'حذف کلیک و پاپ', 5),
    ('01a2ab5a-c7ae-71af-a7a3-83477a93e77b', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'ترمیم صدای آسیب‌دیده', 6),
    ('01a2ab5a-c7ae-7e32-90ee-6016f0f489da', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'پردازش گفتار', 7),
    ('01a2ab5a-c7ae-7acd-bbfb-b528239f9f92', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'تدوین دیالوگ', 8),
    ('01a2ab5a-c7ae-7044-8a3d-173466d7b5d6', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'iZotope RX', 9),
    ('01a2ab5a-c7ae-7a4b-95f8-fed9cad75ac3', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'پردازش تخصصی فایل‌های صوتی', 10),
    ('01a2ab5a-c7ae-73eb-8059-6f8749a3cff9', '01a2ab5a-c7ae-7fa0-90b9-0d5d2b0e5e3c', 'آماده‌سازی صدا برای فیلم و رسانه', 11);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-77cf-b4cc-45c031953a47', 'صدا در سینما، تلویزیون، تئاتر و بازی', 10);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-74bb-a43b-8f3eb1bbf6db', '01a2ab5a-c7ae-77cf-b4cc-45c031953a47', 'صداسازی سینما', 0),
    ('01a2ab5a-c7ae-723a-ad1b-fa926067ca03', '01a2ab5a-c7ae-77cf-b4cc-45c031953a47', 'طراحی صدای تئاتر', 1),
    ('01a2ab5a-c7ae-7851-bcbe-cad8b6b5aab9', '01a2ab5a-c7ae-77cf-b4cc-45c031953a47', 'افکت‌های صوتی', 2),
    ('01a2ab5a-c7ae-77c4-9543-bbc88b4a7d83', '01a2ab5a-c7ae-77cf-b4cc-45c031953a47', 'ADR', 3),
    ('01a2ab5a-c7ae-75b1-b4fc-966d8a6b0fa1', '01a2ab5a-c7ae-77cf-b4cc-45c031953a47', 'صدای محیط', 4),
    ('01a2ab5a-c7ae-707b-bf95-63b78b85697e', '01a2ab5a-c7ae-77cf-b4cc-45c031953a47', 'صدای سه‌بعدی', 5),
    ('01a2ab5a-c7ae-717d-ae30-bd5244547d52', '01a2ab5a-c7ae-77cf-b4cc-45c031953a47', 'Spatial Audio', 6),
    ('01a2ab5a-c7ae-75e2-882e-e4385bc5cd57', '01a2ab5a-c7ae-77cf-b4cc-45c031953a47', 'صدابرداری فیلم', 7),
    ('01a2ab5a-c7ae-7b15-8216-e61997d30125', '01a2ab5a-c7ae-77cf-b4cc-45c031953a47', 'میکس صدای فیلم', 8),
    ('01a2ab5a-c7ae-7717-9366-44eda2ea2a6c', '01a2ab5a-c7ae-77cf-b4cc-45c031953a47', 'صداگذاری و پس‌تولید', 9);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'سیستم‌های صوتی زنده', 11);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-7447-a3d2-92063861e5e6', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'Live Sound Engineering', 0),
    ('01a2ab5a-c7ae-7ea2-988b-ef279e1076bf', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'سیستم‌های PA', 1),
    ('01a2ab5a-c7ae-746d-9372-e8427852b4f6', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'مانیتورینگ صحنه', 2),
    ('01a2ab5a-c7ae-742b-a35b-a1e871a9d8e0', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'میکس FOH', 3),
    ('01a2ab5a-c7ae-7e71-a8af-9fa10a13d98c', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'میکس مانیتور', 4),
    ('01a2ab5a-c7ae-75b8-a772-f3e2f05d52dc', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'میکروفون‌گذاری اجرای زنده', 5),
    ('01a2ab5a-c7ae-7778-8a23-d20ef4980444', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'تجهیزات کنسرت', 6),
    ('01a2ab5a-c7ae-7cf9-bb65-191b4f831ed5', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'پردازشگرهای صوتی', 7),
    ('01a2ab5a-c7ae-7f49-81bc-8fa557243013', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'سیستم‌های دیجیتال میکس', 8),
    ('01a2ab5a-c7ae-713e-b899-fa15b2b4584f', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'طراحی سیستم صوتی سالن', 9),
    ('01a2ab5a-c7ae-7402-9af9-ae2f21d4a44d', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'عیب‌یابی سیستم‌های صوتی', 10),
    ('01a2ab5a-c7ae-70d4-b09c-239b1b3d89b9', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'مدیریت فیدبک', 11),
    ('01a2ab5a-c7ae-7828-b3af-acfebfdb21df', '01a2ab5a-c7ae-73dd-837c-a49f6595361c', 'صدابرداری رویدادها', 12);

INSERT INTO education.category_group (id, name, position) VALUES ('01a2ab5a-c7ae-7082-9664-661a1acdd918', 'شعر، ادبیات و ترانه‌نویسی', 12);
INSERT INTO education.category (id, group_id, name, position) VALUES
    ('01a2ab5a-c7ae-727a-a6e2-8443cf18e52c', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'شعر فارسی', 0),
    ('01a2ab5a-c7ae-7dde-8afa-0a40676ecf67', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'شعر کلاسیک', 1),
    ('01a2ab5a-c7ae-7a9a-b42f-c7eb26858a96', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'شعر معاصر', 2),
    ('01a2ab5a-c7ae-7319-9ba6-ffd652d1dc0e', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'ترانه‌نویسی فارسی', 3),
    ('01a2ab5a-c7ae-7bd0-8f83-058e437b7710', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'ترانه‌نویسی انگلیسی', 4),
    ('01a2ab5a-c7ae-7b55-ade7-ce88658ffadc', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'Lyric Writing', 5),
    ('01a2ab5a-c7ae-7aba-9e7c-8a3888d1dbed', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'Songwriting', 6),
    ('01a2ab5a-c7ae-7d48-94dd-8ae01b974ab0', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'وزن شعر فارسی', 7),
    ('01a2ab5a-c7ae-787b-9712-e6f1b0176169', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'عروض', 8),
    ('01a2ab5a-c7ae-70b9-992c-cd276dcf72ad', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'قافیه‌سازی', 9),
    ('01a2ab5a-c7ae-7e2c-9aeb-f037525cb92d', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'آرایه‌های ادبی', 10),
    ('01a2ab5a-c7ae-7598-b165-2691f6538a87', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'تصویرسازی در شعر', 11),
    ('01a2ab5a-c7ae-70a9-865d-f4b85ee038d0', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'روایت‌پردازی', 12),
    ('01a2ab5a-c7ae-7ff9-9410-d28b8dfe6950', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'ادبیات تطبیقی', 13),
    ('01a2ab5a-c7ae-7d81-8f88-658f06171d28', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'ادبیات مرتبط با موسیقی', 14),
    ('01a2ab5a-c7ae-7206-890c-6e85210fddba', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'هماهنگی متن و ملودی', 15),
    ('01a2ab5a-c7ae-76ed-8b28-5e33ca7f08db', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'نوشتن متن برای موسیقی', 16),
    ('01a2ab5a-c7ae-7d2f-a9b0-51e2620161e5', '01a2ab5a-c7ae-7082-9664-661a1acdd918', 'ترجمه و اقتباس ترانه', 17);
